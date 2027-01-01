package dev.nat.hub.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.RoundedPolygon
import dev.nat.hub.core.Geometry
import dev.nat.hub.core.Geometry.Pt
import dev.nat.hub.core.ShapeId
import kotlin.math.max
import kotlin.math.min

/** Jembatan antara [ShapeSpecs] (pustaka) dan logika murni [Geometry]: garis luar, faktor pembungkus, Path/Shape Compose. */
object GameShapes {
    private const val STEPS = 12
    private val polys = HashMap<ShapeId, RoundedPolygon>()
    private val outlines = HashMap<ShapeId, List<Pt>>()

    fun polygon(id: ShapeId): RoundedPolygon = synchronized(polys) { polys.getOrPut(id) { ShapeSpecs.polygon(id) } }

    private fun cubicPts(c: Cubic) = Geometry.sampleCubic(
        Pt(c.anchor0X, c.anchor0Y), Pt(c.control0X, c.control0Y), Pt(c.control1X, c.control1Y), Pt(c.anchor1X, c.anchor1Y), STEPS,
    )

    /** Titik-titik sepanjang garis luar (satuan bebas, belum dinormalkan). */
    fun outline(id: ShapeId): List<Pt> = synchronized(outlines) { outlines.getOrPut(id) { polygon(id).cubics.flatMap(::cubicPts) } }

    /** Faktor lingkaran pembungkus (1,0 = lingkaran; maks √2) untuk bentuk yang dipas ke kotak persegi. */
    fun boundFactor(id: ShapeId): Float = Geometry.boundFactor(outline(id))

    fun boundFactors(ids: List<ShapeId>): List<Float> = ids.map(::boundFactor)

    /** Path Compose bentuk [id] yang dipas ke kotak persegi sisi min(w,h), dipusatkan di (w,h). */
    fun path(id: ShapeId, width: Float, height: Float): Path {
        val box = Geometry.boundsOf(outline(id))
        val side = min(width, height)
        val span = if (box == null) 1f else max(box.width, box.height).takeIf { it > 0f } ?: 1f
        val k = side / span
        val bx = box?.cx ?: 0f; val by = box?.cy ?: 0f
        val ox = width / 2f; val oy = height / 2f
        fun x(v: Float) = (v - bx) * k + ox
        fun y(v: Float) = (v - by) * k + oy
        val p = Path()
        val cubics = polygon(id).cubics
        if (cubics.isEmpty()) return p
        p.moveTo(x(cubics[0].anchor0X), y(cubics[0].anchor0Y))
        for (c in cubics) p.cubicTo(x(c.control0X), y(c.control0Y), x(c.control1X), y(c.control1Y), x(c.anchor1X), y(c.anchor1Y))
        p.close()
        return p
    }
}

/** Shape Compose untuk `clip`/`background`/`border`. */
class GameShape(private val id: ShapeId) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(GameShapes.path(id, size.width, size.height))
}
