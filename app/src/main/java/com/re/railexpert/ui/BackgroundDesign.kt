package com.re.railexpert.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun Modifier.backgroundDesign(
    design: BackgroundDesign, accent: Color, preview: Boolean, drift: (() -> Offset)?
): Modifier {
    if (design == BackgroundDesign.NONE) return this

    return drawWithCache {
        val width = size.width
        val height = size.height
        val line = accent.copy(alpha = if (preview) .62f else .19f)
        val dot = accent.copy(alpha = if (preview) .85f else .38f)
        val strokeWidth = (if (preview) 1.5.dp else 1.dp).toPx()
        val stroke = Stroke(strokeWidth)
        val route = if (design == BackgroundDesign.ROUTE) Path().apply {
            moveTo(width * .50f, 0f)
            quadraticTo(width * .98f, height * .15f, width * .84f, height * .37f)
            cubicTo(width * .65f, height * .60f, width * .10f, height * .58f, width * .20f, height)
        } else null
        val waves = if (design == BackgroundDesign.WAVES) List(5) { index ->
            val y = height * (.20f + index * .14f)
            Path().apply {
                moveTo(0f, y)
                cubicTo(width * .38f, y - height * .30f, width * .58f, y + height * .30f, width, y)
            }
        } else emptyList()
        val paths = when (design) {
            BackgroundDesign.CONTOURS -> List(6) { index ->
                val x = width * (.13f + index * .14f)
                Path().apply {
                    moveTo(x, 0f)
                    cubicTo(x + width * .35f, height * .26f, x - width * .30f, height * .65f, x, height)
                }
            }
            BackgroundDesign.CHEVRONS -> List(5) { index ->
                val y = height * (.12f + index * .17f)
                Path().apply {
                    moveTo(0f, y + height * .13f)
                    lineTo(width * .50f, y)
                    lineTo(width, y + height * .13f)
                }
            }
            BackgroundDesign.HORIZON -> List(4) { index ->
                val y = height * (.37f + index * .13f)
                Path().apply {
                    moveTo(0f, y)
                    quadraticTo(width * .55f, y - height * .28f, width, y + height * .07f)
                }
            }
            BackgroundDesign.DIAMONDS -> List(5) { index ->
                val dx = width * (.13f + index * .10f)
                val dy = height * (.12f + index * .08f)
                Path().apply {
                    moveTo(width * .5f, height * .5f - dy)
                    lineTo(width * .5f + dx, height * .5f)
                    lineTo(width * .5f, height * .5f + dy)
                    lineTo(width * .5f - dx, height * .5f)
                    close()
                }
            }
            BackgroundDesign.SIGNAL -> List(3) { index ->
                val y = height * (.24f + index * .25f)
                Path().apply {
                    moveTo(0f, y)
                    lineTo(width * .32f, y)
                    lineTo(width * .40f, y - height * .10f)
                    lineTo(width * .50f, y + height * .12f)
                    lineTo(width * .60f, y - height * .05f)
                    lineTo(width * .68f, y)
                    lineTo(width, y)
                }
            }
            else -> emptyList()
        }
        val decorativePath = when (design) {
            BackgroundDesign.NONE, BackgroundDesign.ROUTE, BackgroundDesign.WAVES, BackgroundDesign.RINGS,
            BackgroundDesign.TRACKS, BackgroundDesign.CONTOURS, BackgroundDesign.CHEVRONS, BackgroundDesign.DOTS,
            BackgroundDesign.GRID, BackgroundDesign.HORIZON, BackgroundDesign.RAYS, BackgroundDesign.DIAMONDS,
            BackgroundDesign.SIGNAL -> null
            else -> decorativePattern(design, width, height)
        }
        onDrawBehind {
            val offset = drift?.invoke() ?: Offset.Zero
            clipRect {
                translate(offset.x * width, offset.y * height) {
                    when (design) {
                        BackgroundDesign.NONE -> Unit
                        BackgroundDesign.ROUTE -> {
                            drawPath(requireNotNull(route), line, style = stroke)
                            drawCircle(dot, (if (preview) 3.dp else 4.dp).toPx(), Offset(width * .84f, height * .37f))
                        }
                        BackgroundDesign.WAVES -> waves.forEach { drawPath(it, line, style = stroke) }
                        BackgroundDesign.RINGS -> {
                            val center = Offset(width * .83f, height * .55f)
                            repeat(6) { index ->
                                drawCircle(line, minOf(width, height) * (.14f + index * .095f), center, style = stroke)
                            }
                            drawCircle(dot, (if (preview) 2.5.dp else 3.dp).toPx(), center)
                        }
                        BackgroundDesign.CONTOURS, BackgroundDesign.CHEVRONS, BackgroundDesign.HORIZON,
                        BackgroundDesign.DIAMONDS, BackgroundDesign.SIGNAL -> paths.forEach { drawPath(it, line, style = stroke) }
                        BackgroundDesign.DOTS -> {
                            val count = if (preview) 5 else 11
                            repeat(count) { row ->
                                repeat(count) { column ->
                                    drawCircle(line, (if (preview) 1.dp else 2.dp).toPx(),
                                        Offset(width * (column + .5f) / count, height * (row + .5f) / count))
                                }
                            }
                        }
                        BackgroundDesign.GRID -> {
                            repeat(8) { index ->
                                val x = width * (index + 1) / 9
                                val y = height * (index + 1) / 9
                                drawLine(line, Offset(x, 0f), Offset(x, height), strokeWidth)
                                drawLine(line, Offset(0f, y), Offset(width, y), strokeWidth)
                            }
                            drawCircle(dot, (if (preview) 2.dp else 4.dp).toPx(), Offset(width / 3, height * 2 / 3))
                        }
                        BackgroundDesign.RAYS -> {
                            val origin = Offset(width * .12f, height)
                            repeat(9) { index ->
                                drawLine(line, origin, Offset(width * index / 6, -height * .12f), strokeWidth)
                            }
                            repeat(4) { index ->
                                drawLine(line, origin, Offset(width, height * index / 5), strokeWidth)
                            }
                        }
                        BackgroundDesign.TRACKS -> {
                            val start = Offset(width * -.08f, height * .90f)
                            val end = Offset(width * 1.08f, height * .14f)
                            val spacing = Offset(width * .025f, minOf(width, height) * .085f)
                            drawLine(line, start - spacing, end - spacing, strokeWidth)
                            drawLine(line, start + spacing, end + spacing, strokeWidth)
                            repeat(if (preview) 10 else 26) { index ->
                                val point = start + (end - start) * (index / if (preview) 9f else 25f)
                                drawLine(line, point - spacing * 1.45f, point + spacing * 1.45f, strokeWidth)
                            }
                        }
                        else -> decorativePath?.let { drawPath(it, line, style = stroke) }
                    }
                }
            }
        }
    }
}


private fun decorativePattern(design: BackgroundDesign, width: Float, height: Float): Path = Path().apply {
    fun start(x: Float, y: Float) = moveTo(x * width, y * height)
    fun end(x: Float, y: Float) = lineTo(x * width, y * height)
    fun curve(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
        cubicTo(x1 * width, y1 * height, x2 * width, y2 * height, x * width, y * height)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        start(x1, y1)
        end(x2, y2)
    }

    when (design) {
        BackgroundDesign.HERRINGBONE -> repeat(5) { column ->
            repeat(7) { row ->
                val x = column * .20f
                val y = row * .16f - if (column % 2 == 0) .08f else 0f
                line(x, y, x + .20f, y + if (column % 2 == 0) .08f else -.08f)
            }
        }
        BackgroundDesign.CROSSHATCH -> repeat(15) { index ->
            val x = index * .13f - .45f
            line(x, 0f, x + .45f, 1f)
            line(x + .45f, 0f, x, 1f)
        }
        BackgroundDesign.HONEYCOMB -> repeat(6) { row ->
            repeat(6) { column ->
                val cx = (column + if (row % 2 == 0) .0f else .5f) * .20f
                val cy = row * .21f
                repeat(6) { corner ->
                    val angle = PI * (corner / 3.0 + .5)
                    val x = cx + .11547f * cos(angle).toFloat()
                    val y = cy + .14f * sin(angle).toFloat()
                    if (corner == 0) start(x, y) else end(x, y)
                }
                close()
            }
        }
        BackgroundDesign.BRICK -> repeat(7) { row ->
            val y = row / 7f
            line(0f, y, 1f, y)
            repeat(6) { column ->
                val x = (column + if (row % 2 == 0) .0f else .5f) / 5f
                line(x, y, x, (row + 1) / 7f)
            }
        }
        BackgroundDesign.PINSTRIPE -> repeat(10) { index ->
            val x = index / 9f
            line(x, 0f, x, 1f)
            line(x + .018f, 0f, x + .018f, 1f)
        }
        BackgroundDesign.TICKS -> repeat(5) { column ->
            repeat(11) { row ->
                val x = .15f + column * .175f
                val y = .08f + row * .084f
                line(x, y, x + if (row % 5 == 0) .105f else .05f, y)
            }
        }
        BackgroundDesign.CIRCUIT -> repeat(5) { index ->
            val x = .12f + index * .17f
            start(x, 0f)
            end(x, .24f + index * .08f)
            end(x + .09f, .34f + index * .08f)
            end(x + .09f, .91f)
            line(x + .06f, .91f, x + .12f, .91f)
        }
        BackgroundDesign.CONSTELLATION -> repeat(4) { group ->
            val x = .08f + (group % 2) * .52f
            val y = .14f + (group / 2) * .48f
            val points = listOf(x to y, x + .12f to y + .17f, x + .30f to y + .05f, x + .36f to y + .26f)
            start(x, y)
            points.drop(1).forEach { (px, py) -> end(px, py) }
            points.forEach { (px, py) ->
                line(px - .017f, py, px + .017f, py)
                line(px, py - .026f, px, py + .026f)
            }
        }
        BackgroundDesign.FAN -> repeat(9) { index ->
            val x = .15f + index * .13f
            start(-.05f, .89f)
            curve(.12f, .30f, x - .12f, .14f, x, 0f)
        }
        BackgroundDesign.EDDIES -> repeat(4) { group ->
            val cx = .25f + (group % 2) * .50f
            val cy = .27f + (group / 2) * .47f
            repeat(35) { index ->
                val progress = index / 34f
                val angle = progress * 5 * PI
                val x = cx + .21f * progress * cos(angle).toFloat()
                val y = cy + .19f * progress * sin(angle).toFloat()
                if (index == 0) start(x, y) else end(x, y)
            }
        }
        BackgroundDesign.SCALLOPS -> repeat(5) { row ->
            repeat(6) { column ->
                val x = column * .20f - if (row % 2 == 0) .10f else 0f
                val y = .19f + row * .19f
                start(x, y)
                curve(x + .04f, y - .20f, x + .16f, y - .20f, x + .20f, y)
            }
        }
        BackgroundDesign.INTERCHANGE -> repeat(4) { index ->
            val y = .08f + index * .11f
            start(0f, y)
            curve(.37f, y, .53f, .78f - y, 1f, .86f - y)
            start(0f, .89f - y)
            curve(.34f, .89f - y, .57f, y + .10f, 1f, y + .10f)
        }
        BackgroundDesign.SWITCHBACK -> repeat(5) { index ->
            val gap = .04f * index
            start(0f, .12f + gap)
            end(.83f, .12f + gap)
            curve(1.0f, .12f + gap, 1.0f, .52f + gap, .83f, .52f + gap)
            end(.24f, .52f + gap)
            curve(.03f, .52f + gap, .03f, .86f + gap, .24f, .86f + gap)
            end(1f, .86f + gap)
        }
        BackgroundDesign.BRIDGES -> repeat(3) { row ->
            val y = .25f + row * .31f
            line(0f, y - .09f, 1f, y - .09f)
            repeat(3) { index ->
                val x = index / 3f
                start(x, y + .10f)
                curve(x + .07f, y - .10f, x + .26f, y - .10f, x + .3333f, y + .10f)
            }
        }
        BackgroundDesign.TUNNELS -> repeat(6) { index ->
            val inset = .045f + index * .065f
            val top = .08f + index * .12f
            start(inset, 1f)
            end(inset, .66f)
            curve(inset, top, 1f - inset, top, 1f - inset, .66f)
            end(1f - inset, 1f)
        }
        BackgroundDesign.STEPS -> repeat(5) { index ->
            val offset = index * .12f
            start(0f, .58f + offset)
            repeat(5) { step ->
                val x = (step + 1) * .20f
                val y = .58f + offset - step * .14f
                end(x, y)
                end(x, y - .14f)
            }
        }
        BackgroundDesign.RIPPLES -> repeat(8) { index ->
            val dx = .06f + index * .075f
            val dy = .035f + index * .045f
            start(.50f - dx, .62f)
            curve(.50f - dx, .62f - dy, .50f + dx, .62f - dy, .50f + dx, .62f)
            curve(.50f + dx, .62f + dy, .50f - dx, .62f + dy, .50f - dx, .62f)
            close()
        }
        BackgroundDesign.LOOPS -> repeat(5) { index ->
            val y = .13f + index * .18f
            start(.14f, y)
            curve(.14f, y - .16f, .86f, y - .16f, .86f, y)
            curve(.86f, y + .16f, .14f, y + .16f, .14f, y)
            close()
        }
        BackgroundDesign.BRAID -> repeat(3) { index ->
            val y = .30f + index * .20f
            start(0f, y)
            curve(.19f, y - .26f, .31f, y - .26f, .50f, y)
            curve(.69f, y + .26f, .81f, y + .26f, 1f, y)
            start(0f, y)
            curve(.19f, y + .26f, .31f, y + .26f, .50f, y)
            curve(.69f, y - .26f, .81f, y - .26f, 1f, y)
        }
        BackgroundDesign.MOSAIC -> repeat(5) { row ->
            repeat(5) { column ->
                val x = column * .20f
                val y = row * .20f
                line(x, y, x + .20f, y)
                line(x, y, x, y + .20f)
                if ((row + column) % 2 == 0) line(x, y, x + .20f, y + .20f)
                else line(x + .20f, y, x, y + .20f)
            }
        }
        else -> Unit
    }
}
