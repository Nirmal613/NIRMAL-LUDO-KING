package com.example.ludo.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class BoardPoint(val x: Float, val y: Float)

data class RadialCellGeometry(
    val center: BoardPoint,
    val corners: List<BoardPoint>,
    val trackIndex: Int? = null,
    val homeArmIndex: Int? = null,
    val isStartForArm: Int? = null,
    val isStarSafe: Boolean = false
)

data class RadialYardGeometry(
    val armIndex: Int,
    val center: BoardPoint,
    val radius: Float,
    val slots: List<BoardPoint>
)

/**
 * Unified 2-to-6 player Ludo board topology.
 *
 * - 2, 3, 4 players use the classic 15x15 cross board (52 main track cells, 4 corners).
 * - 5 players use a symmetric Pentagonal 5-arm star board (65 main track cells).
 * - 6 players use a symmetric Hexagonal 6-arm star board (78 main track cells).
 */
class BoardTopology(val playerCount: Int) {

    init {
        require(playerCount in 2..6) { "Player count must be between 2 and 6, got $playerCount" }
    }

    val isRadialBoard: Boolean = playerCount >= 5
    val armCount: Int = if (isRadialBoard) playerCount else 4
    val cellsPerArm: Int = 13
    val trackSize: Int = armCount * cellsPerArm // 52 (4p), 65 (5p), 78 (6p)
    val lastOuterStep: Int = trackSize - 2    // 50 (4p), 63 (5p), 76 (6p)
    val homeStretchLength: Int = 5
    val goalStep: Int = lastOuterStep + homeStretchLength + 1 // 56 (4p), 69 (5p), 82 (6p)

    val activeArms: List<Int> = when (playerCount) {
        2 -> listOf(0, 2) // Opposite corners for balanced 2-player play
        3 -> listOf(0, 1, 2)
        4 -> listOf(0, 1, 2, 3)
        5 -> listOf(0, 1, 2, 3, 4)
        else -> listOf(0, 1, 2, 3, 4, 5)
    }

    fun startTrackIndex(armIndex: Int): Int = (armIndex % armCount) * cellsPerArm

    fun isSafeTrackIndex(trackIndex: Int): Boolean {
        val local = ((trackIndex % cellsPerArm) + cellsPerArm) % cellsPerArm
        return local == 0 || local == 8
    }

    fun isStartTrackIndex(trackIndex: Int): Boolean {
        val local = ((trackIndex % cellsPerArm) + cellsPerArm) % cellsPerArm
        return local == 0
    }

    fun startArmForTrackIndex(trackIndex: Int): Int? {
        val mod = ((trackIndex % trackSize) + trackSize) % trackSize
        return if (mod % cellsPerArm == 0) mod / cellsPerArm else null
    }

    fun toTrackIndex(armIndex: Int, progress: Int): Int? {
        if (progress < 0 || progress > lastOuterStep) return null
        return (startTrackIndex(armIndex) + progress) % trackSize
    }

    fun tokenBoardPoint(armIndex: Int, tokenIndex: Int, progress: Int): BoardPoint {
        return when {
            progress < 0 -> yardSlotPoint(armIndex, tokenIndex)
            progress <= lastOuterStep -> {
                val trackIdx = toTrackIndex(armIndex, progress) ?: 0
                outerCellCenter(trackIdx)
            }
            progress < goalStep -> {
                val stretchIdx = progress - lastOuterStep - 1 // 0..4
                homeStretchCenter(armIndex, stretchIdx)
            }
            else -> goalSlotPoint(armIndex, tokenIndex)
        }
    }

    fun yardSlotPoint(armIndex: Int, tokenIndex: Int): BoardPoint {
        return if (!isRadialBoard) {
            classicYardSlot(armIndex, tokenIndex)
        } else {
            radialYards[armIndex].slots[tokenIndex.coerceIn(0, 3)]
        }
    }

    fun outerCellCenter(trackIndex: Int): BoardPoint {
        val idx = ((trackIndex % trackSize) + trackSize) % trackSize
        return if (!isRadialBoard) {
            val (r, c) = CLASSIC_TRACK_COORDS[idx]
            BoardPoint((c + 0.5f) / 15f, (r + 0.5f) / 15f)
        } else {
            radialOuterCells[idx].center
        }
    }

    fun homeStretchCenter(armIndex: Int, stretchIdx: Int): BoardPoint {
        val clamped = stretchIdx.coerceIn(0, 4)
        return if (!isRadialBoard) {
            val (r, c) = CLASSIC_HOME_STRETCH[armIndex][clamped]
            BoardPoint((c + 0.5f) / 15f, (r + 0.5f) / 15f)
        } else {
            radialHomeCells[armIndex][clamped].center
        }
    }

    fun goalSlotPoint(armIndex: Int, tokenIndex: Int): BoardPoint {
        val offsets = listOf(-0.014f to -0.008f, 0.014f to -0.008f, -0.010f to 0.012f, 0.010f to 0.012f)
        val (dx, dy) = offsets[tokenIndex.coerceIn(0, 3)]
        return if (!isRadialBoard) {
            val base = when (armIndex) {
                0 -> BoardPoint(0.50f, 0.56f)
                1 -> BoardPoint(0.44f, 0.50f)
                2 -> BoardPoint(0.50f, 0.44f)
                else -> BoardPoint(0.56f, 0.50f)
            }
            BoardPoint(base.x + dx * 0.7f, base.y + dy * 0.7f)
        } else {
            val theta = armAngleRad(armIndex)
            val dist = radialInnerRadius * 0.56f
            val bx = 0.5f + dist * cos(theta).toFloat()
            val by = 0.5f + dist * sin(theta).toFloat()
            BoardPoint(bx + dx * 0.6f, by + dy * 0.6f)
        }
    }

    // --- Radial Geometry Precomputation for 5 & 6 Player Balanced Star Boards ---

    val radialInnerRadius: Float = if (armCount == 5) 0.132f else 0.148f
    val radialOuterRadius: Float = 0.456f
    private val radialRingCount: Int = 6
    private val radialDr: Float = (radialOuterRadius - radialInnerRadius) / radialRingCount
    private val radialLaneWidth: Float = if (armCount == 5) 0.052f else 0.049f

    fun armAngleRad(armIndex: Int): Double {
        val deg = 90.0 + (armIndex % armCount) * (360.0 / armCount)
        return deg * PI / 180.0
    }

    val radialPolygonVertices: List<BoardPoint> by lazy {
        val halfStep = PI / armCount
        (0 until armCount).map { k ->
            val a = armAngleRad(k) - halfStep
            // Match exact arm edge width at inner radius
            val rCorner = radialInnerRadius / cos(halfStep).toFloat()
            BoardPoint(
                0.5f + rCorner * cos(a).toFloat(),
                0.5f + rCorner * sin(a).toFloat()
            )
        }
    }

    private fun radialCellQuad(armIndex: Int, ring: Int, laneOffset: Int): Pair<BoardPoint, List<BoardPoint>> {
        val theta = armAngleRad(armIndex)
        val ux = cos(theta).toFloat()
        val uy = sin(theta).toFloat()
        // Looking outward along +u:
        // leftSide = (-sin theta, cos theta) -> for theta=90deg (down), (-1, 0) = screen left (inward-going lane)
        // rightSide = (sin theta, -cos theta) -> for theta=90deg (down), (+1, 0) = screen right (outward-going lane)
        val sx = sin(theta).toFloat()
        val sy = -cos(theta).toFloat()

        val r0 = radialInnerRadius + ring * radialDr
        val r1 = r0 + radialDr
        val w0 = (laneOffset - 0.5f) * radialLaneWidth
        val w1 = (laneOffset + 0.5f) * radialLaneWidth

        fun pt(r: Float, w: Float) = BoardPoint(0.5f + r * ux + w * sx, 0.5f + r * uy + w * sy)

        val p1 = pt(r0, w0)
        val p2 = pt(r1, w0)
        val p3 = pt(r1, w1)
        val p4 = pt(r0, w1)
        val center = pt((r0 + r1) * 0.5f, (w0 + w1) * 0.5f)
        return center to listOf(p1, p2, p3, p4)
    }

    val radialOuterCells: List<RadialCellGeometry> by lazy {
        if (!isRadialBoard) emptyList()
        else {
            val cells = MutableList<RadialCellGeometry?>(trackSize) { null }
            for (k in 0 until armCount) {
                val nextArm = (k + 1) % armCount
                // c = 0..4: inward lane (laneOffset = -1) on arm k, ring 4 down to 0
                for (c in 0..4) {
                    val ring = 4 - c
                    val (center, corners) = radialCellQuad(k, ring, -1)
                    val idx = k * cellsPerArm + c
                    cells[idx] = RadialCellGeometry(
                        center = center,
                        corners = corners,
                        trackIndex = idx,
                        isStartForArm = if (c == 0) k else null,
                        isStarSafe = c == 0
                    )
                }
                // c = 5..10: outward lane (laneOffset = +1) on nextArm, ring 0 up to 5
                for (c in 5..10) {
                    val ring = c - 5
                    val (center, corners) = radialCellQuad(nextArm, ring, +1)
                    val idx = k * cellsPerArm + c
                    cells[idx] = RadialCellGeometry(
                        center = center,
                        corners = corners,
                        trackIndex = idx,
                        isStarSafe = (c == 8)
                    )
                }
                // c = 11: outer middle cap (laneOffset = 0, ring 5) on nextArm
                run {
                    val (center, corners) = radialCellQuad(nextArm, 5, 0)
                    val idx = k * cellsPerArm + 11
                    cells[idx] = RadialCellGeometry(
                        center = center,
                        corners = corners,
                        trackIndex = idx
                    )
                }
                // c = 12: outer corner on inward lane (laneOffset = -1, ring 5) of nextArm
                run {
                    val (center, corners) = radialCellQuad(nextArm, 5, -1)
                    val idx = k * cellsPerArm + 12
                    cells[idx] = RadialCellGeometry(
                        center = center,
                        corners = corners,
                        trackIndex = idx
                    )
                }
            }
            cells.map { it!! }
        }
    }

    val radialHomeCells: List<List<RadialCellGeometry>> by lazy {
        if (!isRadialBoard) emptyList()
        else {
            (0 until armCount).map { k ->
                (0 until homeStretchLength).map { step ->
                    val ring = 4 - step // outer ring 4 inward to ring 0
                    val (center, corners) = radialCellQuad(k, ring, 0)
                    RadialCellGeometry(
                        center = center,
                        corners = corners,
                        homeArmIndex = k
                    )
                }
            }
        }
    }

    val radialYards: List<RadialYardGeometry> by lazy {
        if (!isRadialBoard) emptyList()
        else {
            val podDist = if (armCount == 5) 0.348f else 0.362f
            val podRadius = if (armCount == 5) 0.095f else 0.082f
            val slotDelta = podRadius * 0.40f
            (0 until armCount).map { k ->
                // Place yard k cleanly in the wedge adjacent to arm k's start square (inward side)
                val halfStep = PI / armCount
                val yardAngle = armAngleRad(k) + halfStep
                // Wait: let's check which side of arm k has the start square (c=0, laneOffset=-1)!
                // For theta=90deg (bottom), laneOffset=-1 is screen LEFT (angle 126deg for 5p, 120deg for 6p)!
                // Moving from 90deg toward 180deg IS +halfStep! So yardAngle = armAngleRad(k) + halfStep sits RIGHT beside start square k!
                val cx = 0.5f + podDist * cos(yardAngle).toFloat()
                val cy = 0.5f + podDist * sin(yardAngle).toFloat()
                val slots = listOf(
                    BoardPoint(cx - slotDelta, cy - slotDelta),
                    BoardPoint(cx + slotDelta, cy - slotDelta),
                    BoardPoint(cx - slotDelta, cy + slotDelta),
                    BoardPoint(cx + slotDelta, cy + slotDelta)
                )
                RadialYardGeometry(
                    armIndex = k,
                    center = BoardPoint(cx, cy),
                    radius = podRadius,
                    slots = slots
                )
            }
        }
    }

    private fun classicYardSlot(armIndex: Int, tokenIndex: Int): BoardPoint {
        // 4 Classic 6x6 corner yards on 15x15 grid
        // Arm 0 (Bottom-Left): rows 9..14, cols 0..5 -> center (12, 3)
        // Arm 1 (Top-Left): rows 0..5, cols 0..5 -> center (3, 3)
        // Arm 2 (Top-Right): rows 0..5, cols 9..14 -> center (3, 12)
        // Arm 3 (Bottom-Right): rows 9..14, cols 9..14 -> center (12, 12)
        val (baseRow, baseCol) = when (armIndex) {
            0 -> 9f to 0f
            1 -> 0f to 0f
            2 -> 0f to 9f
            else -> 9f to 9f
        }
        val offsets = listOf(
            1.8f to 1.8f,
            1.8f to 4.2f,
            4.2f to 1.8f,
            4.2f to 4.2f
        )
        val (dr, dc) = offsets[tokenIndex.coerceIn(0, 3)]
        return BoardPoint((baseCol + dc) / 15f, (baseRow + dr) / 15f)
    }

    companion object {
        // 52 outer cells (row, col) in 15x15 classic Ludo grid, starting at Bottom-Left Arm Start (13, 6)
        val CLASSIC_TRACK_COORDS: List<Pair<Int, Int>> = listOf(
            // 0..4: Bottom arm left column going UP
            13 to 6, 12 to 6, 11 to 6, 10 to 6, 9 to 6,
            // 5..10: Left arm bottom row going LEFT
            8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0,
            // 11..12: Left middle & top-left corner
            7 to 0, 6 to 0,
            // 13..17: Left arm top row going RIGHT (13 = Green start)
            6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5,
            // 18..23: Top arm left column going UP
            5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6,
            // 24..25: Top middle & top-right corner
            0 to 7, 0 to 8,
            // 26..30: Top arm right column going DOWN (26 = Yellow start)
            1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8,
            // 31..36: Right arm top row going RIGHT
            6 to 9, 6 to 10, 6 to 11, 6 to 12, 6 to 13, 6 to 14,
            // 37..38: Right middle & bottom-right corner
            7 to 14, 8 to 14,
            // 39..43: Right arm bottom row going LEFT (39 = Blue start)
            8 to 13, 8 to 12, 8 to 11, 8 to 10, 8 to 9,
            // 44..49: Bottom arm right column going DOWN
            9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8, 14 to 8,
            // 50..51: Bottom middle & bottom-left corner
            14 to 7, 14 to 6
        )

        val CLASSIC_HOME_STRETCH: List<List<Pair<Int, Int>>> = listOf(
            // Arm 0 (Bottom-Left): up col 7
            listOf(13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7),
            // Arm 1 (Top-Left): right row 7
            listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5),
            // Arm 2 (Top-Right): down col 7
            listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7),
            // Arm 3 (Bottom-Right): left row 7
            listOf(7 to 13, 7 to 12, 7 to 11, 7 to 10, 7 to 9)
        )
    }
}
