package com.missedcall.reporter.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*

/** Builds the widgets of the app in one consistent style. All UI is built in code, no XML layouts. */
class Kit(val activity: Activity, val p: Palette, val rtl: Boolean) {
    var scroll: ScrollView? = null
        private set

    fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()

    fun tv(text: String, size: Float = 16f, bold: Boolean = false, color: Int = p.text): TextView = TextView(activity).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        setPadding(0, dp(4), 0, dp(4))
    }
    fun hint(text: String) = tv(text, 14f, color = p.hint)
    fun error(): TextView = tv("", 14f, color = p.bad).apply { visibility = View.GONE }
    fun section(text: String) = tv(text, 19f, true).apply { setPadding(0, dp(20), 0, dp(4)) }

    private fun shape(fill: Int, stroke: Int? = null, radius: Int = 10) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); if (stroke != null) setStroke(dp(1), stroke)
    }

    /** The brand gradient, top-left to bottom-right (135 degrees). */
    private fun gradient(radius: Int) = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(p.gradientStart, p.gradientEnd))
        .apply { cornerRadius = dp(radius).toFloat() }

    /** Header bar with the brand gradient: [title] and an optional [trailing] view. */
    fun header(title: String, size: Float = 22f, trailing: View? = null): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(12), dp(14)); background = gradient(16)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        addView(tv(title, size, true, p.onGradient).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        if (trailing != null) addView(trailing)
    }
    /** Small translucent button that sits on the gradient header. */
    fun onBrandButton(text: String, onClick: () -> Unit): Button = Button(activity).apply {
        this.text = text; textSize = 14f; isAllCaps = false; setTextColor(p.onGradient); stateListAnimator = null
        background = GradientDrawable().apply { setColor(0x33FFFFFF); cornerRadius = dp(10).toFloat() }
        minimumHeight = dp(40); minHeight = dp(40); setPadding(dp(14), 0, dp(14), 0)
        setOnClickListener { onClick() }; Motion.pressable(this)
    }

    /** Main action button, full width, brand gradient. */
    fun btn(text: String, onClick: () -> Unit): Button = Button(activity).apply {
        this.text = text; textSize = 16f; isAllCaps = false; setTextColor(p.onPrimary)
        background = shape(p.primary, null, 12); minimumHeight = dp(52); stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        setOnClickListener { onClick() }; Motion.pressable(this)
    }
    /** Secondary action button with an outline. */
    fun outline(text: String, onClick: () -> Unit): Button = Button(activity).apply {
        this.text = text; textSize = 15f; isAllCaps = false; setTextColor(p.brandText)
        background = shape(p.card, p.stroke); minimumHeight = dp(44); stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        setOnClickListener { onClick() }; Motion.pressable(this)
    }
    /** Small inline button. */
    fun small(text: String, color: Int = p.primary, onClick: () -> Unit): Button = Button(activity).apply {
        this.text = text; textSize = 14f; isAllCaps = false; setTextColor(p.onPrimary)
        background = shape(color, null, 8); minimumHeight = dp(36); minHeight = dp(36); stateListAnimator = null
        setPadding(dp(14), 0, dp(14), 0)
        setOnClickListener { onClick() }; Motion.pressable(this)
    }
    fun link(text: String, onClick: () -> Unit): TextView = tv(text, 16f, color = p.hint).apply {
        setPadding(0, dp(16), 0, dp(8)); setOnClickListener { onClick() }
    }

    fun edit(hint: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText = EditText(activity).apply {
        this.hint = hint; setText(value); inputType = type; textSize = 17f
        setTextColor(p.text); setHintTextColor(p.hint)
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        background = shape(p.card, p.stroke, 10)
        setPadding(dp(14), dp(12), dp(14), dp(12)); minimumHeight = dp(52)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
    }
    fun onText(e: EditText, f: (String) -> Unit) = e.addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { f(s?.toString() ?: "") }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })

    fun card(fill: Int = p.card, stroke: Int = p.stroke): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = shape(fill, stroke, 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(6), 0, dp(6)) }
    }

    fun switch(text: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch = Switch(activity).apply {
        this.text = text; textSize = 16f; setTextColor(p.text); isChecked = checked
        switchPadding = dp(12); minimumHeight = dp(48)
        setOnCheckedChangeListener { _, on -> onChange(on) }
    }

    /** A row of exclusive choices. The selected one is filled. */
    fun segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        options.forEachIndexed { i, label ->
            val on = i == selected
            addView(Button(activity).apply {
                text = label; textSize = 15f; isAllCaps = false; stateListAnimator = null; minimumHeight = dp(44)
                setTextColor(if (on) p.onPrimary else p.text)
                background = if (on) shape(p.primary, null, 10) else shape(p.card, p.stroke, 10)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) }
                setOnClickListener { if (!on) onSelect(i) }
            })
        }
    }

    fun spinner(items: List<String>, selected: Int, onSelect: (Int) -> Unit): Spinner = Spinner(activity).apply {
        background = shape(p.card, p.stroke, 10)
        minimumHeight = dp(52)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        adapter = object : android.widget.BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int): Any = items[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View =
                tv(items[position], 17f, color = p.text).apply { setPadding(dp(10), dp(12), dp(10), dp(12)) }
            override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View =
                tv(items[position], 17f, color = p.text).apply { setPadding(dp(12), dp(14), dp(12), dp(14)) }
        }
        setSelection(selected)
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) { onSelect(position) }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    fun row(vararg views: View): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        views.forEach { addView(it) }
    }

    /** A coloured dot used on the status card. */
    fun dot(color: Int): View = View(activity).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(10) }
    }

    /** Wraps [content] in a scrolling page. Returns the root to hand to Host.setPage. */
    fun page(onSwipe: ((forward: Boolean) -> Unit)? = null, content: LinearLayout.() -> Unit): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(24)) }
        root.content()
        val sv = ScrollView(activity).apply { addView(root); isFillViewport = true }
        scroll = sv
        val frame: android.view.ViewGroup = if (onSwipe != null) SwipeLayout(activity, rtl, onSwipe) else FrameLayout(activity)
        frame.addView(sv, FrameLayout.LayoutParams(-1, -1))
        frame.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        frame.setBackgroundColor(p.background)
        Motion.stagger(root)
        return frame
    }

    /** Scrolls so that [v] is visible. */
    fun scrollTo(v: View) {
        val sv = scroll ?: return
        var y = 0; var cur: View = v
        while (cur.parent is View && cur.parent !== sv) { y += cur.top; cur = cur.parent as View }
        y += cur.top
        sv.post { sv.smoothScrollTo(0, maxOf(0, y - dp(80))) }
    }
}
