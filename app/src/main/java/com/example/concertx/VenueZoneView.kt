package com.example.concertx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class VenueZoneView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var layoutKind: VenueLayout = VenueLayout.CONCERT
        set(value) { if (field == value) return; field = value; rebuildGeometry(); updateDescription(); planDirty = true; invalidate() }
    var selectedZone: TicketZone? = null
        set(value) { if (field == value) return; field = value; updateDescription(); planDirty = true; invalidate() }
    var onZoneSelected: ((TicketZone) -> Unit)? = null

    private val ink = context.getColor(R.color.cx_ink)
    private val gold = context.getColor(R.color.cx_amber)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val labelTypeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    private var cachedPlan: Bitmap? = null
    private var planDirty = true
    private var cachedFontScale = -1f
    private val destination = RectF()
    private val hitRegions = mutableMapOf<TicketZone, Region>()
    private var seatPoints = FloatArray(0)
    private val paths = linkedMapOf<TicketZone, Path>()
    private val stage = RectF()
    private val sectors = mutableListOf<Path>()
    private val vipBlocks = mutableListOf<RectF>()
    private val floor = RectF(82f, 166f, 278f, 246f)
    private var downX = 0f
    private var downY = 0f
    private var touchedZone: TicketZone? = null
    private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        rebuildGeometry()
        updateDescription()
    }

    private fun ovalPoint(oval: RectF, angle: Float): android.graphics.PointF {
        val rad = Math.toRadians(angle.toDouble())
        return android.graphics.PointF(oval.centerX() + oval.width() / 2f * kotlin.math.cos(rad).toFloat(),
            oval.centerY() + oval.height() / 2f * kotlin.math.sin(rad).toFloat())
    }

    private fun sector(outer: RectF, inner: RectF, start: Float, sweep: Float) = Path().apply {
        arcTo(outer, start, sweep)
        val end = ovalPoint(inner, start + sweep)
        lineTo(end.x, end.y)
        arcTo(inner, start + sweep, -sweep)
        close()
    }

    private fun rebuildGeometry() {
        sectors.clear()
        vipBlocks.clear()
        val stands = Path()
        if (layoutKind == VenueLayout.STADIUM) {
            val outer = RectF(22f, 8f, 338f, 306f)
            val inner = RectF(76f, 47f, 284f, 258f)
            for (index in 0 until 16) {
                if (index == 11 || index == 12) continue
                sectors += sector(outer, inner, index * 22.5f + 1.5f, 19.5f)
            }
        } else {
            for (top in listOf(82f, 130f, 178f, 226f)) {
                for (left in listOf(24f, 296f)) {
                    sectors += Path().apply {
                        addRoundRect(RectF(left, top, left + 40f, top + 40f), 3f, 3f, Path.Direction.CW)
                    }
                }
            }
            for (index in 0 until 6) {
                val left = 28f + index * 51f
                sectors += Path().apply {
                    addRoundRect(RectF(left, 274f, left + 47f, 306f), 3f, 3f, Path.Direction.CW)
                }
            }
        }
        sectors.forEach { stands.addPath(it) }
        stands.addRoundRect(RectF(135f, 274f, 225f, 294f), 4f, 4f, Path.Direction.CW)
        paths[TicketZone.TRIBUNE] = stands
        stage.set(if (layoutKind == VenueLayout.STADIUM) RectF(123f, 25f, 237f, 64f) else RectF(100f, 24f, 260f, 64f))
        val stadium = layoutKind == VenueLayout.STADIUM
        vipBlocks += RectF(if (stadium) 100f else 88f, 88f, 164f, 151f)
        vipBlocks += RectF(196f, 88f, if (stadium) 260f else 272f, 151f)
        vipBlocks += RectF(166f, 126f, 194f, 154f)
        paths[TicketZone.VIP] = Path().apply {
            vipBlocks.forEach { addRoundRect(it, 5f, 5f, Path.Direction.CW) }
        }
        paths[TicketZone.FESTIVAL] = Path().apply {
            addRoundRect(floor, 6f, 6f, Path.Direction.CW)
            if (stadium) {
                val stadiumFloor = Path().apply { addOval(RectF(76f, 47f, 284f, 258f), Path.Direction.CW) }
                op(stadiumFloor, Path.Op.INTERSECT)
            }
        }
        val clip = Region(0, 0, 360, 320)
        paths.forEach { (zone, path) -> hitRegions[zone] = Region().apply { setPath(path, clip) } }
        val points = ArrayList<Float>()
        for (y in 14..300 step 7) for (x in 28..332 step 7) {
            if (hitRegions.getValue(TicketZone.TRIBUNE).contains(x, y)) {
                points.add(x.toFloat()); points.add(y.toFloat())
            }
        }
        seatPoints = points.toFloatArray()
    }

    private fun updateDescription() {
        contentDescription = "${layoutKind.label}. Stage at the top. VIP in front, Festival on the floor, Tribune around the outside. " +
            (selectedZone?.let { "${it.label} selected. " } ?: "No zone selected. ") +
            "Select a zone using the choices below the diagram."
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = MeasureSpec.getSize(widthMeasureSpec)
        val desiredHeight = (availableWidth * 320f / 360f).toInt()
        setMeasuredDimension(resolveSize(availableWidth, widthMeasureSpec), resolveSize(desiredHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val renderWidth = width.coerceAtMost(960)
        val renderHeight = (height.toFloat() * renderWidth / width).toInt().coerceAtLeast(1)
        var plan = cachedPlan
        if (plan == null || plan.width != renderWidth || plan.height != renderHeight) {
            plan = Bitmap.createBitmap(renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
            cachedPlan = plan
            planDirty = true
        }
        val fontScale = resources.configuration.fontScale
        if (planDirty || cachedFontScale != fontScale) {
            plan.eraseColor(Color.TRANSPARENT)
            drawPlan(Canvas(plan), renderWidth, renderHeight)
            planDirty = false
            cachedFontScale = fontScale
        }
        destination.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawBitmap(plan, null, destination, bitmapPaint)
    }

    override fun onDetachedFromWindow() {
        cachedPlan = null
        planDirty = true
        super.onDetachedFromWindow()
    }

    private fun drawPlan(canvas: Canvas, renderWidth: Int, renderHeight: Int) {
        canvas.save()
        canvas.scale(renderWidth / 360f, renderHeight / 320f)
        paint.style = Paint.Style.FILL
        paint.color = ink
        canvas.drawRoundRect(RectF(0f, 0f, 360f, 320f), 18f, 18f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.rgb(65, 70, 91)
        canvas.drawRoundRect(RectF(74f, 76f, 286f, 254f), 12f, 12f, paint)
        TicketZone.entries.forEach { zone ->
            val selected = selectedZone == zone
            paint.style = Paint.Style.FILL
            paint.color = zoneFill(zone, selected)
            canvas.drawPath(paths.getValue(zone), paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (selected) 2.5f else 0.8f
            paint.color = if (selected) Color.rgb(255, 234, 184) else Color.rgb(109, 119, 142)
            canvas.drawPath(paths.getValue(zone), paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = if (selectedZone == TicketZone.TRIBUNE) Color.rgb(125, 94, 43) else Color.rgb(123, 144, 169)
        canvas.drawPoints(seatPoints, paint)
        paint.strokeCap = Paint.Cap.BUTT

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = ink
        canvas.drawLine(180f, 167f, 180f, 187f, paint)
        canvas.drawLine(180f, 227f, 180f, 245f, paint)
        canvas.drawLine(83f, 206f, 117f, 206f, paint)
        canvas.drawLine(243f, 206f, 277f, 206f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(237, 239, 245)
        canvas.drawRoundRect(stage, 5f, 5f, paint)
        canvas.drawRect(RectF(174f, 64f, 186f, 112f), paint)
        canvas.drawRoundRect(RectF(156f, 108f, 204f, 119f), 3f, 3f, paint)
        drawLabel(canvas, "STAGE", stage.centerX(), stage.centerY() + 4f, ink, 12f)
        drawLabel(canvas, "VIP", vipBlocks[0].centerX(), 118f, ink, 13f)
        drawLabel(canvas, "VIP", vipBlocks[1].centerX(), 118f, ink, 13f)
        drawZoneLabel(canvas, TicketZone.FESTIVAL, 208f)
        paint.color = zoneFill(TicketZone.TRIBUNE, selectedZone == TicketZone.TRIBUNE)
        canvas.drawRoundRect(RectF(135f, 274f, 225f, 294f), 4f, 4f, paint)
        drawZoneLabel(canvas, TicketZone.TRIBUNE, 288f)
        if (selectedZone == TicketZone.VIP) {
            paint.color = ink
            canvas.drawCircle(180f, 140f, 8f, paint)
            drawLabel(canvas, "\u2713", 180f, 144f, gold, 12f)
        }
        canvas.restore()
    }

    private fun zoneFill(zone: TicketZone, selected: Boolean): Int = when (zone) {
        TicketZone.TRIBUNE -> if (selected) Color.rgb(223, 184, 108) else Color.rgb(48, 66, 89)
        TicketZone.FESTIVAL -> if (selected) Color.rgb(163, 190, 228) else Color.rgb(84, 94, 136)
        TicketZone.VIP -> if (selected) gold else Color.rgb(194, 161, 99)
    }

    private fun drawZoneLabel(canvas: Canvas, zone: TicketZone, y: Float) {
        val selected = selectedZone == zone
        drawLabel(canvas, zone.label + if (selected) "  \u2713" else "", 180f, y,
            if (selected) ink else Color.rgb(237, 239, 245), 13f)
    }

    private fun drawLabel(canvas: Canvas, value: String, x: Float, y: Float, color: Int, size: Float) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = size * resources.configuration.fontScale.coerceAtMost(1.25f)
        paint.typeface = labelTypeface
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(value, x, y, paint)
    }

    private fun zoneAt(x: Float, y: Float): TicketZone? {
        if (width == 0 || height == 0) return null
        val localX = x * 360f / width
        val localY = y * 320f / height
        if (stage.contains(localX, localY)) return null
        return TicketZone.entries.reversed().firstOrNull { zone ->
            hitRegions.getValue(zone).contains(localX.toInt(), localY.toInt())
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y
                touchedZone = zoneAt(event.x, event.y)
                return touchedZone != null
            }
            MotionEvent.ACTION_MOVE -> if (abs(event.x - downX) > slop || abs(event.y - downY) > slop) touchedZone = null
            MotionEvent.ACTION_UP -> {
                val zone = touchedZone
                touchedZone = null
                if (zone != null && zoneAt(event.x, event.y) == zone) {
                    selectedZone = zone
                    performClick()
                    onZoneSelected?.invoke(zone)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> touchedZone = null
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
