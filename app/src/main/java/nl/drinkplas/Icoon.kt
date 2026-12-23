package nl.drinkplas

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun fotoBestand(context: Context, naam: String) = File(File(context.filesDir, "fotos").apply { mkdirs() }, naam)

/** Het plaatje van een drank: een eigen foto, of anders het getekende icoon. */
@Composable
fun DrankPlaatje(drank: Drank?, maat: Dp = 56.dp) {
    val context = LocalContext.current
    val foto by produceState<ImageBitmap?>(null, drank?.foto) {
        value = drank?.foto?.let { naam ->
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(fotoBestand(context, naam).path)?.asImageBitmap() }
        }
    }
    val f = foto
    if (f != null) Image(f, null, Modifier.size(maat).clip(CircleShape), contentScale = ContentScale.Crop)
    else VormIcoon(drank?.vorm ?: Vorm.GLAS, Color(drank?.kleur ?: 0xFF7CC4F5.toInt()), maat)
}

@Composable
fun VormIcoon(vorm: Vorm, kleur: Color, maat: Dp = 56.dp) {
    Canvas(Modifier.size(maat)) {
        // Alle vormen zijn getekend op een veld van 100 x 100.
        scale(size.width / 100f, size.height / 100f, Offset.Zero) { teken(vorm, kleur) }
    }
}

private val RAND = Color(0xFF6B7785)
private val GLASKLEUR = Color(0xFFE6EEF5)
private val PORSELEIN = Color(0xFFFDFDFD)
private val LIJN = Stroke(3.5f, join = StrokeJoin.Round, cap = StrokeCap.Round)

private fun pad(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}

private fun DrawScope.vlak(p: Path, vulling: Color) {
    drawPath(p, vulling)
    drawPath(p, RAND, style = LIJN)
}

private fun DrawScope.blok(x: Float, y: Float, b: Float, h: Float, r: Float, vulling: Color, rand: Boolean = true) {
    drawRoundRect(vulling, Offset(x, y), Size(b, h), CornerRadius(r), Fill)
    if (rand) drawRoundRect(RAND, Offset(x, y), Size(b, h), CornerRadius(r), LIJN)
}

private fun DrawScope.teken(vorm: Vorm, kleur: Color) {
    when (vorm) {
        Vorm.KOPJE -> {
            drawArc(RAND, -80f, 170f, false, Offset(62f, 42f), Size(24f, 24f), style = Stroke(5f))
            val kop = Path().apply {
                moveTo(18f, 36f); lineTo(72f, 36f)
                cubicTo(72f, 64f, 62f, 74f, 45f, 74f); cubicTo(28f, 74f, 18f, 64f, 18f, 36f); close()
            }
            vlak(kop, PORSELEIN)
            drawOval(kleur, Offset(18f, 28f), Size(54f, 16f))
            drawOval(RAND, Offset(18f, 28f), Size(54f, 16f), style = LIJN)
            drawLine(RAND, Offset(14f, 82f), Offset(76f, 82f), 5f, StrokeCap.Round)
        }
        Vorm.MOK -> {
            drawArc(RAND, -90f, 180f, false, Offset(56f, 36f), Size(28f, 30f), style = Stroke(6f))
            blok(20f, 24f, 50f, 62f, 8f, PORSELEIN)
            drawOval(kleur, Offset(20f, 17f), Size(50f, 16f))
            drawOval(RAND, Offset(20f, 17f), Size(50f, 16f), style = LIJN)
        }
        Vorm.GLAS -> {
            drawPath(pad(25f, 14f, 75f, 14f, 68f, 88f, 32f, 88f), GLASKLEUR)
            drawPath(pad(27.3f, 30f, 72.7f, 30f, 67.5f, 87f, 32.5f, 87f), kleur)
            drawPath(pad(25f, 14f, 75f, 14f, 68f, 88f, 32f, 88f), RAND, style = LIJN)
            drawLine(Color.White.copy(alpha = .55f), Offset(36f, 38f), Offset(39f, 76f), 4f, StrokeCap.Round)
        }
        Vorm.BLIKJE -> {
            blok(29f, 10f, 42f, 80f, 9f, Color(0xFFCBD3DA))
            blok(27f, 19f, 46f, 62f, 5f, kleur)
            drawLine(Color.White.copy(alpha = .8f), Offset(33f, 62f), Offset(67f, 42f), 7f, StrokeCap.Round)
            drawLine(RAND, Offset(44f, 14f), Offset(56f, 14f), 3f, StrokeCap.Round)
        }
        Vorm.FLES -> {
            val fles = Path().apply {
                moveTo(42f, 18f); lineTo(58f, 18f); lineTo(58f, 30f)
                cubicTo(58f, 38f, 68f, 38f, 68f, 50f); lineTo(68f, 84f)
                cubicTo(68f, 90f, 66f, 92f, 60f, 92f); lineTo(40f, 92f)
                cubicTo(34f, 92f, 32f, 90f, 32f, 84f); lineTo(32f, 50f)
                cubicTo(32f, 38f, 42f, 38f, 42f, 30f); close()
            }
            vlak(fles, kleur)
            blok(39f, 7f, 22f, 11f, 3f, Color(0xFFCBD3DA))
            blok(32f, 56f, 36f, 18f, 0f, PORSELEIN)
        }
        Vorm.PAK -> {
            vlak(pad(28f, 34f, 38f, 16f, 62f, 16f, 72f, 34f), PORSELEIN)
            blok(36f, 8f, 28f, 8f, 1f, PORSELEIN)
            blok(28f, 34f, 44f, 56f, 2f, kleur)
            drawCircle(Color.White.copy(alpha = .85f), 11f, Offset(50f, 60f))
        }
        Vorm.WIJNGLAS -> {
            fun kelk(y: Float) = Path().apply {
                moveTo(30f, y); lineTo(70f, y); cubicTo(74f, 46f, 66f, 58f, 50f, 58f); cubicTo(34f, 58f, 26f, 46f, 30f, y); close()
            }
            drawPath(kelk(10f), GLASKLEUR)
            drawPath(kelk(30f), kleur)
            drawPath(kelk(10f), RAND, style = LIJN)
            drawLine(RAND, Offset(50f, 58f), Offset(50f, 88f), 4f)
            drawLine(RAND, Offset(34f, 89f), Offset(66f, 89f), 5f, StrokeCap.Round)
        }
        Vorm.BIERGLAS -> {
            drawArc(RAND, -90f, 180f, false, Offset(54f, 38f), Size(30f, 32f), style = Stroke(6f))
            blok(22f, 22f, 46f, 66f, 5f, kleur)
            blok(20f, 14f, 50f, 18f, 9f, PORSELEIN)
            listOf(35f, 45f, 55f).forEach {
                drawLine(Color.White.copy(alpha = .5f), Offset(it, 42f), Offset(it, 78f), 4f, StrokeCap.Round)
            }
        }
        Vorm.COCKTAIL -> {
            drawLine(RAND, Offset(56f, 44f), Offset(74f, 8f), 3.5f, StrokeCap.Round)
            drawPath(pad(18f, 20f, 82f, 20f, 50f, 58f), GLASKLEUR)
            drawPath(pad(26.4f, 30f, 73.6f, 30f, 50f, 58f), kleur)
            drawPath(pad(18f, 20f, 82f, 20f, 50f, 58f), RAND, style = LIJN)
            drawCircle(Color(0xFFD32F2F), 7f, Offset(34f, 20f))
            drawLine(RAND, Offset(50f, 58f), Offset(50f, 88f), 4f)
            drawLine(RAND, Offset(34f, 89f), Offset(66f, 89f), 5f, StrokeCap.Round)
        }
    }
}
