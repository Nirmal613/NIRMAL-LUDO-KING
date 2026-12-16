package com.example.ludo.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ludo.engine.BoardPoint
import com.example.ludo.engine.BoardTopology
import com.example.ludo.engine.LudoGameState
import com.example.ludo.engine.PlayerColor
import com.example.ludo.engine.PlayerState
import com.example.ludo.engine.TokenSkin
import com.example.ludo.engine.TurnPhase
import com.example.ui.theme.BoardBorderGold
import com.example.ui.theme.IvoryBoard
import com.example.ui.theme.IvoryTileAlt
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavyDeep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class RenderedToken(
    val seatIndex: Int,
    val tokenIndex: Int,
    val color: PlayerColor,
    val x: Float,
    val y: Float,
    val isMovable: Boolean,
    val isCurrentPlayer: Boolean
)

@Composable
fun LudoBoardCanvas(
    gameState: LudoGameState,
    tokenSkin: TokenSkin,
    onTokenTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val topology = gameState.topology
    val pulseTransition = rememberInfiniteTransition(label = "movable_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    // Group tokens sharing the exact same board point so stacked tokens fan out neatly and remain tappable
    val basePoints = gameState.players.flatMap { player ->
        player.tokens.map { token ->
            val pt = topology.tokenBoardPoint(player.armIndex, token.tokenIndex, token.progress)
            Triple(player.seatIndex, token.tokenIndex, pt)
        }
    }

    val groupedBySpot = basePoints.groupBy { (_, _, pt) ->
        "${(pt.x * 200).toInt()}_${(pt.y * 200).toInt()}"
    }

    val animatedTokens = mutableListOf<RenderedToken>()
    for (player in gameState.players) {
        val isCurrent = player.seatIndex == gameState.currentTurnSeat
        for (token in player.tokens) {
            val basePt = topology.tokenBoardPoint(player.armIndex, token.tokenIndex, token.progress)
            val key = "${(basePt.x * 200).toInt()}_${(basePt.y * 200).toInt()}"
            val group = groupedBySpot[key].orEmpty()
            val posInGroup = group.indexOfFirst { it.first == player.seatIndex && it.second == token.tokenIndex }
                .coerceAtLeast(0)
            val stackCount = group.size
            val offsetMag = if (stackCount <= 1) 0f else if (topology.isRadialBoard) 0.013f else 0.014f
            val angle = if (stackCount <= 1) 0.0 else (2.0 * PI * posInGroup / stackCount)
            val targetX = basePt.x + offsetMag * cos(angle).toFloat()
            val targetY = basePt.y + offsetMag * sin(angle).toFloat()

            val animX by animateFloatAsState(
                targetValue = targetX,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "tx_${player.seatIndex}_${token.tokenIndex}"
            )
            val animY by animateFloatAsState(
                targetValue = targetY,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "ty_${player.seatIndex}_${token.tokenIndex}"
            )

            val isMovable = isCurrent &&
                gameState.turnPhase == TurnPhase.SELECTING_TOKEN &&
                token.tokenIndex in gameState.movableTokenIndices

            animatedTokens += RenderedToken(
                seatIndex = player.seatIndex,
                tokenIndex = token.tokenIndex,
                color = player.color,
                x = animX,
                y = animY,
                isMovable = isMovable,
                isCurrentPlayer = isCurrent
            )
        }
    }

    // Draw non-movable tokens first, movable tokens on top so they are easy to see & tap
    val orderedTokens = animatedTokens.sortedWith(compareBy<RenderedToken> { it.isMovable }.thenBy { it.isCurrentPlayer })

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(RoyalNavyDeep)
            .border(3.dp, BoardBorderGold, RoundedCornerShape(22.dp))
            .testTag("ludo_board_canvas")
            .pointerInput(gameState.currentTurnSeat, gameState.turnPhase, gameState.movableTokenIndices) {
                detectTapGestures { offset ->
                    if (gameState.turnPhase != TurnPhase.SELECTING_TOKEN) return@detectTapGestures
                    val nx = offset.x / size.width.toFloat()
                    val ny = offset.y / size.height.toFloat()
                    val hit = orderedTokens
                        .filter { it.isMovable }
                        .minByOrNull { hypot(it.x - nx, it.y - ny) }
                    if (hit != null && hypot(hit.x - nx, hit.y - ny) <= 0.085f) {
                        onTokenTap(hit.tokenIndex)
                    }
                }
            }
    ) {
        if (topology.isRadialBoard) {
            drawRadialStarBoard(topology, gameState.players)
        } else {
            drawClassicCrossBoard(topology, gameState.players)
        }

        val tokenRadius = if (topology.isRadialBoard) size.minDimension * 0.022f else size.minDimension * 0.025f
        for (tok in orderedTokens) {
            drawStyledToken(
                center = Offset(tok.x * size.width, tok.y * size.height),
                radius = tokenRadius,
                color = tok.color,
                skin = tokenSkin,
                isMovable = tok.isMovable,
                pulseScale = pulse
            )
        }
    }
}

private fun DrawScope.drawClassicCrossBoard(
    topology: BoardTopology,
    players: List<PlayerState>
) {
    val cell = size.width / 15f
    drawRect(color = IvoryBoard, size = size)

    val playerByArm = players.associateBy { it.armIndex }

    // 1. Draw all 52 outer track cells
    for (idx in 0 until topology.trackSize) {
        val (r, c) = BoardTopology.CLASSIC_TRACK_COORDS[idx]
        val startArm = topology.startArmForTrackIndex(idx)
        val isSafe = topology.isSafeTrackIndex(idx)
        val startColor = startArm?.let { arm -> playerByArm[arm]?.color?.primary ?: defaultArmColor(arm).primary }
        val bg = startColor ?: if (idx % 2 == 0) IvoryBoard else IvoryTileAlt
        val topLeft = Offset(c * cell, r * cell)
        drawRect(color = bg, topLeft = topLeft, size = Size(cell, cell))
        drawRect(
            color = Color(0x331B264B),
            topLeft = topLeft,
            size = Size(cell, cell),
            style = Stroke(width = 1.2f)
        )
        if (isSafe) {
            drawStarIcon(
                center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                outerR = cell * 0.34f,
                color = if (startColor != null) Color.White else RoyalGold
            )
        }
    }

    // 2. Draw Home Stretches (4 arms)
    for (arm in 0 until 4) {
        val armColor = playerByArm[arm]?.color ?: defaultArmColor(arm)
        val isActiveArm = playerByArm.containsKey(arm)
        val fill = if (isActiveArm) armColor.primary else armColor.light.copy(alpha = 0.45f)
        for ((r, c) in BoardTopology.CLASSIC_HOME_STRETCH[arm]) {
            val topLeft = Offset(c * cell, r * cell)
            drawRect(color = fill, topLeft = topLeft, size = Size(cell, cell))
            drawRect(color = Color.White.copy(alpha = 0.55f), topLeft = topLeft, size = Size(cell, cell), style = Stroke(1.3f))
        }
    }

    // 3. Draw 4 Corner Yards
    val yardAnchors = listOf(0 to 9, 0 to 0, 9 to 0, 9 to 9) // arm 0=BL, 1=TL, 2=TR, 3=BR
    for (arm in 0 until 4) {
        val (colStart, rowStart) = yardAnchors[arm]
        val armColor = playerByArm[arm]?.color ?: defaultArmColor(arm)
        val isActive = playerByArm.containsKey(arm)
        val yardRectTopLeft = Offset(colStart * cell, rowStart * cell)
        val yardSize = Size(6f * cell, 6f * cell)
        drawRect(
            color = if (isActive) armColor.primary else Color(0xFFD7D2C3),
            topLeft = yardRectTopLeft,
            size = yardSize
        )
        // Inner white rounded pod
        val pad = cell * 0.72f
        drawRoundRect(
            color = IvoryBoard,
            topLeft = Offset(yardRectTopLeft.x + pad, yardRectTopLeft.y + pad),
            size = Size(yardSize.width - pad * 2f, yardSize.height - pad * 2f),
            cornerRadius = CornerRadius(cell * 0.75f, cell * 0.75f)
        )
        drawRoundRect(
            color = if (isActive) armColor.primary.copy(alpha = 0.55f) else Color.Gray.copy(alpha = 0.35f),
            topLeft = Offset(yardRectTopLeft.x + pad, yardRectTopLeft.y + pad),
            size = Size(yardSize.width - pad * 2f, yardSize.height - pad * 2f),
            cornerRadius = CornerRadius(cell * 0.75f, cell * 0.75f),
            style = Stroke(width = 2.4f)
        )
        // 4 circular sockets
        for (t in 0..3) {
            val pt = topology.yardSlotPoint(arm, t)
            val cPos = Offset(pt.x * size.width, pt.y * size.height)
            drawCircle(
                color = if (isActive) armColor.light else Color(0xFFEAE5D8),
                radius = cell * 0.52f,
                center = cPos
            )
            drawCircle(
                color = if (isActive) armColor.primary else Color.Gray.copy(alpha = 0.4f),
                radius = cell * 0.52f,
                center = cPos,
                style = Stroke(width = 2.2f)
            )
        }
    }

    // 4. Draw Center Home Triangles (rows 6..8, cols 6..8)
    val left = 6f * cell
    val top = 6f * cell
    val right = 9f * cell
    val bottom = 9f * cell
    val center = Offset(7.5f * cell, 7.5f * cell)

    val triangleConfigs = listOf(
        Triple(0, Offset(left, bottom), Offset(right, bottom)), // Arm 0 bottom
        Triple(1, Offset(left, top), Offset(left, bottom)),     // Arm 1 left
        Triple(2, Offset(left, top), Offset(right, top)),       // Arm 2 top
        Triple(3, Offset(right, top), Offset(right, bottom))    // Arm 3 right
    )
    for ((arm, p1, p2) in triangleConfigs) {
        val armColor = playerByArm[arm]?.color ?: defaultArmColor(arm)
        val isActive = playerByArm.containsKey(arm)
        val path = Path().apply {
            moveTo(center.x, center.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            close()
        }
        drawPath(path, color = if (isActive) armColor.primary else armColor.light.copy(alpha = 0.5f))
        drawPath(path, color = Color.White, style = Stroke(width = 2.5f))
    }
    drawCircle(color = RoyalGold, radius = cell * 0.42f, center = center)
    drawCircle(color = Color.White, radius = cell * 0.42f, center = center, style = Stroke(2f))
}

private fun DrawScope.drawRadialStarBoard(
    topology: BoardTopology,
    players: List<PlayerState>
) {
    // Rich radial navy velvet backing behind the star arms
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1F2B56), Color(0xFF0E152E)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension * 0.65f
        ),
        size = size
    )
    val playerByArm = players.associateBy { it.armIndex }

    // 1. Draw Yards (nested between arms)
    for (yard in topology.radialYards) {
        val armColor = playerByArm[yard.armIndex]?.color ?: defaultArmColor(yard.armIndex)
        val centerPx = Offset(yard.center.x * size.width, yard.center.y * size.height)
        val radiusPx = yard.radius * size.minDimension
        drawCircle(color = armColor.primary, radius = radiusPx, center = centerPx)
        drawCircle(color = RoyalGold, radius = radiusPx, center = centerPx, style = Stroke(3f))
        drawCircle(color = IvoryBoard, radius = radiusPx * 0.78f, center = centerPx)
        for (slot in yard.slots) {
            val sPx = Offset(slot.x * size.width, slot.y * size.height)
            drawCircle(color = armColor.light, radius = radiusPx * 0.22f, center = sPx)
            drawCircle(color = armColor.primary, radius = radiusPx * 0.22f, center = sPx, style = Stroke(2f))
        }
    }

    // 2. Draw all Outer Track Quads
    for (cell in topology.radialOuterCells) {
        val path = cell.corners.toPath(size)
        val startColor = cell.isStartForArm?.let { arm ->
            (playerByArm[arm]?.color ?: defaultArmColor(arm)).primary
        }
        val fill = startColor ?: if ((cell.trackIndex ?: 0) % 2 == 0) IvoryBoard else IvoryTileAlt
        drawPath(path, color = fill)
        drawPath(path, color = Color(0x441B264B), style = Stroke(width = 1.4f))
        if (cell.isStarSafe) {
            drawStarIcon(
                center = Offset(cell.center.x * size.width, cell.center.y * size.height),
                outerR = size.minDimension * 0.017f,
                color = if (startColor != null) Color.White else RoyalGold
            )
        }
    }

    // 3. Draw Home Stretch Quads
    for (arm in 0 until topology.armCount) {
        val armColor = playerByArm[arm]?.color ?: defaultArmColor(arm)
        for (cell in topology.radialHomeCells[arm]) {
            val path = cell.corners.toPath(size)
            drawPath(path, color = armColor.primary)
            drawPath(path, color = Color.White.copy(alpha = 0.65f), style = Stroke(width = 1.4f))
        }
    }

    // 4. Draw Central N-gon Home Triangles
    val verts = topology.radialPolygonVertices
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    for (arm in 0 until topology.armCount) {
        val armColor = playerByArm[arm]?.color ?: defaultArmColor(arm)
        val p1 = verts[arm]
        val p2 = verts[(arm + 1) % topology.armCount]
        val path = Path().apply {
            moveTo(center.x, center.y)
            lineTo(p1.x * size.width, p1.y * size.height)
            lineTo(p2.x * size.width, p2.y * size.height)
            close()
        }
        drawPath(path, color = armColor.primary)
        drawPath(path, color = Color.White, style = Stroke(width = 2.2f))
    }
    drawCircle(color = RoyalGold, radius = size.minDimension * 0.032f, center = center)
    drawCircle(color = Color.White, radius = size.minDimension * 0.032f, center = center, style = Stroke(2.2f))
}

private fun List<BoardPoint>.toPath(size: Size): Path {
    return Path().apply {
        if (isNotEmpty()) {
            moveTo(first().x * size.width, first().y * size.height)
            for (i in 1 until this@toPath.size) {
                lineTo(this@toPath[i].x * size.width, this@toPath[i].y * size.height)
            }
            close()
        }
    }
}

private fun DrawScope.drawStyledToken(
    center: Offset,
    radius: Float,
    color: PlayerColor,
    skin: TokenSkin,
    isMovable: Boolean,
    pulseScale: Float
) {
    if (isMovable) {
        drawCircle(
            color = RoyalGold.copy(alpha = 0.35f),
            radius = radius * 1.45f * pulseScale,
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = radius * 1.24f * pulseScale,
            center = center,
            style = Stroke(width = 2.6f)
        )
    }

    // Ground drop shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.38f),
        radius = radius * 1.02f,
        center = Offset(center.x + radius * 0.14f, center.y + radius * 0.22f)
    )

    // Outer metallic/white ring
    val rimColor = when (skin) {
        TokenSkin.CROWNED_KING, TokenSkin.IMPERIAL_LOTUS -> RoyalGold
        else -> Color.White
    }
    drawCircle(color = rimColor, radius = radius, center = center)
    drawCircle(color = color.primary, radius = radius * 0.82f, center = center)

    // Skin-specific inner emblem
    when (skin) {
        TokenSkin.CLASSIC_PAWN -> {
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = radius * 0.35f,
                center = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f)
            )
            drawCircle(color = color.light, radius = radius * 0.32f, center = center)
        }
        TokenSkin.CROWNED_KING -> {
            drawStarIcon(center, radius * 0.48f, RoyalGold)
        }
        TokenSkin.GEM_ORB -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, color.light, color.primary),
                    center = Offset(center.x - radius * 0.2f, center.y - radius * 0.2f),
                    radius = radius * 0.8f
                ),
                radius = radius * 0.68f,
                center = center
            )
        }
        TokenSkin.STAR_SHIELD -> {
            drawStarIcon(center, radius * 0.54f, Color.White)
        }
        TokenSkin.IMPERIAL_LOTUS -> {
            drawCircle(color = RoyalGold, radius = radius * 0.42f, center = center, style = Stroke(width = 2.5f))
            drawCircle(color = Color.White, radius = radius * 0.22f, center = center)
        }
    }
}

private fun DrawScope.drawStarIcon(center: Offset, outerR: Float, color: Color) {
    val innerR = outerR * 0.44f
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = -PI / 2.0 + i * (PI / 5.0)
        val px = center.x + r * cos(angle).toFloat()
        val py = center.y + r * sin(angle).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color = color)
}

private fun defaultArmColor(armIndex: Int): PlayerColor =
    PlayerColor.entries[armIndex.coerceIn(0, PlayerColor.entries.lastIndex)]
