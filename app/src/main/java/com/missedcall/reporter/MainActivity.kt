package com.missedcall.reporter

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    companion object { const val RC_PICK_CONTACT = 4201 }

    private lateinit var st: Store
    private val reporter: ProfileReporter = NoOpProfileReporter()
    private var ar = true
    private var step = 0
    private var screen = "dash"
    private val ui = Handler(Looper.getMainLooper())
    private var poll: Runnable? = null

    // recipient fields being edited, kept in a draft so nothing typed is lost when the
    // screen is rebuilt (returning from the contact picker, a permission dialog, app info...)
    private var draft: MutableList<String>? = null
    private var draftScreen = ""
    private var simDraft: Int? = null
    private var pickTargetIndex = -1

    private fun tr(a: String, e: String) = if (ar) a else e
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // ---------- UI helpers ----------
    private fun tv(text: String, size: Float = 16f, bold: Boolean = false, color: Int = Color.parseColor("#222222")): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setPadding(0, dp(4), 0, dp(4))
        }
    private fun btn(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text; textSize = 16f; isAllCaps = false
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply { setColor(Color.parseColor("#1B5E20")); cornerRadius = dp(10).toFloat() }
        setOnClickListener { onClick() }
        minimumHeight = dp(52)
    }
    private fun edit(hint: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText = EditText(this).apply {
        this.hint = hint; setText(value); inputType = type; textSize = 17f
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#DDDDDD")) }
        val lp = LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, dp(6), 0, dp(6)); layoutParams = lp
    }
    private fun page(content: LinearLayout.() -> Unit) {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(24)) }
        root.content()
        val sv = ScrollView(this).apply { addView(root); isFillViewport = true }
        sv.layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        setContentView(sv)
    }
    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()
    private fun validNum(n: String): Boolean = Regex("^\\+?[0-9]{7,15}$").matches(n.replace(" ", "").replace("-", ""))
    private fun cleanNum(n: String) = n.replace(" ", "").replace("-", "")
    private fun simpleWatcher(onChange: (String) -> Unit) = object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { onChange(s?.toString() ?: "") }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    }

    // ---------- lifecycle ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        st = Store(this); ar = st.lang == "ar"
        render()
    }
    override fun onResume() {
        super.onResume()
        if (st.setupDone && st.monitoring && Perms.allGranted(this)) {
            MonitorService.start(this); CatchUpJob.schedule(this)
            val app = applicationContext
            Runner.run { Reporter.checkAndReport(app, "app-open"); ui.post { if (screen == "dash" && st.setupDone) render() } }
        }
        if (screen == "dash" || !st.setupDone) render()
    }
    override fun onPause() { super.onPause(); poll?.let { ui.removeCallbacks(it) } }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) { super.onRequestPermissionsResult(rc, p, r); render() }
    @Deprecated("") override fun onBackPressed() {
        if (st.setupDone && screen != "dash") { screen = "dash"; render() }
        else if (!st.setupDone && step > 0) { step--; render() }
        else super.onBackPressed()
    }

    private fun render() {
        ar = st.lang == "ar"
        when {
            !st.setupDone -> wizard()
            screen == "settings" -> settings()
            else -> dashboard()
        }
    }

    // ---------- permissions ----------
    private fun permItems(): List<Triple<String, String, String>> = listOf( // perm, ar, en
        Triple(Manifest.permission.SEND_SMS, "إرسال الرسائل SMS (لازم)", "Send SMS (required)"),
        Triple(Manifest.permission.READ_CALL_LOG, "قراءة سجل المكالمات (لازم)", "Read call log (required)"),
        Triple(Manifest.permission.READ_PHONE_STATE, "حالة الهاتف والشرائح (لازم)", "Phone state and SIMs (required)"),
        Triple(Manifest.permission.READ_CONTACTS, "جهات الاتصال لمعرفة اسم المتصل (لازم)", "Contacts for caller names (required)")
    )
    private fun openAppSettings() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    private fun askPerm(p: String) {
        if (st.permAsked(p) && !shouldShowRequestPermissionRationale(p)) { openAppSettings() }
        else { st.setPermAsked(p); requestPermissions(arrayOf(p), 1) }
    }
    private fun batteryOk() = (getSystemService(PowerManager::class.java)).isIgnoringBatteryOptimizations(packageName)
    private fun askBattery() {
        try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
        catch (e: Exception) { try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (e2: Exception) { openAppSettings() } }
    }

    // ---------- wizard ----------
    private fun wizard() {
        page {
            addView(tv(tr("الإعداد - خطوة ${step + 1} من 5", "Setup - step ${step + 1} of 5"), 14f, color = Color.GRAY))
            when (step) {
                0 -> {
                    addView(tv("Missed Call Alert", 26f, true))
                    addView(tv(tr("لو فاتتك مكالمة، التطبيق بيبعت SMS تلقائي بتفاصيلها لحد تحدده (لحد 4 أرقام)، من غير ما تلمس الموبايل. بيراقب المكالمات الجديدة بس من بعد ما تخلص الإعداد.",
                        "When you miss a call, the app automatically sends an SMS about it to up to 4 numbers you choose, without touching this phone. It only watches new calls from the moment setup ends."), 18f))
                    addView(btn(tr("ابدأ", "Start")) { step = 1; render() })
                }
                1 -> {
                    addView(tv(tr("بياناتك", "Your details"), 24f, true))
                    addView(tv(tr("اسمك بيظهر في كل تقرير عشان المستلم يعرف إن المكالمة كانت ليك.", "Your name appears in every report so the receiver knows the call was for you.")))
                    val n = edit(tr("الاسم بالكامل", "Full name"), st.owner)
                    val co = edit(tr("الشركة", "Company"), st.company)
                    addView(n); addView(co)
                    val err = tv("", 14f, color = Color.RED); addView(err)
                    addView(btn(tr("التالي", "Next")) {
                        if (n.text.isBlank() || co.text.isBlank()) { err.text = tr("لازم تكتب الاسم والشركة.", "Name and company are both required."); return@btn }
                        st.owner = n.text.toString().trim(); st.company = co.text.toString().trim()
                        reporter.report(st.owner, st.company); step = 2; render()
                    })
                }
                2 -> {
                    addView(tv(tr("الأذونات", "Permissions"), 24f, true))
                    for ((p, a, e) in permItems()) {
                        val ok = Perms.has(this@MainActivity, p)
                        val row = card()
                        row.addView(tv((if (ok) "✔ " else "✖ ") + tr(a, e), 16f, color = if (ok) Color.parseColor("#1B5E20") else Color.parseColor("#B71C1C")))
                        if (!ok) row.addView(btn(tr("امنح الإذن", "Grant")) { askPerm(p) })
                        addView(row)
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        val ok = Perms.has(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS)
                        val row = card()
                        row.addView(tv((if (ok) "✔ " else "• ") + tr("الإشعارات (موصى به)", "Notifications (recommended)")))
                        if (!ok) row.addView(btn(tr("امنح الإذن", "Grant")) { askPerm(Manifest.permission.POST_NOTIFICATIONS) })
                        addView(row)
                    }
                    run {
                        val ok = batteryOk(); val row = card()
                        row.addView(tv((if (ok) "✔ " else "• ") + tr("عدم تقييد البطارية (موصى به، عشان التطبيق يفضل شغال)", "Unrestricted battery use (recommended, keeps the app running)")))
                        if (!ok) row.addView(btn(tr("افتح إعدادات البطارية", "Open battery settings")) { askBattery() })
                        addView(row)
                    }
                    val rs = card()
                    rs.addView(tv(tr("لو إذن الـ SMS اترفض:", "If SMS permission is refused:"), 16f, true))
                    rs.addView(tv(tr("اقفل التطبيق، اضغط مطولًا على أيقونته، اختار معلومات التطبيق (App info)، اضغط النقط التلاتة فوق، اختار \"السماح بالإعدادات المقيدة\" (Allow restricted settings)، وارجع امنح إذن الـ SMS.",
                        "close this app, long-press its icon, tap App info, tap the three dots at the top, choose 'Allow restricted settings', then come back and grant SMS permission."), 15f))
                    rs.addView(btn(tr("افتح معلومات التطبيق", "Open App info")) { openAppSettings() })
                    addView(rs)
                    val err = tv("", 14f, color = Color.RED); addView(err)
                    addView(btn(tr("التالي", "Next")) {
                        if (!Perms.allGranted(this@MainActivity)) err.text = tr("لازم تمنح كل الأذونات اللي علامتها (لازم) الأول.", "Grant all the (required) permissions first.")
                        else { step = 3; render() }
                    })
                }
                3 -> {
                    addView(tv(tr("الأرقام والشريحة", "Recipients and SIM"), 24f, true))
                    addView(tv(tr("رقم واحد على الأقل بيستلم التقارير. تقدر تختار الرقم من جهات الاتصال.", "At least one number receives the reports. You can pick a number from your contacts."), 15f))
                    val fields = recipientFields(this, "wizard")
                    val sim = simSpinner(this)
                    val err = tv("", 14f, color = Color.RED); addView(err)
                    addView(btn(tr("التالي", "Next")) {
                        val e = saveRecipients(fields, sim)
                        if (e != null) err.text = e else { draft = null; step = 4; render() }
                    })
                }
                else -> {
                    addView(tv(tr("جاهز", "All set"), 24f, true))
                    addView(tv(tr("هنبدأ المراقبة دلوقتي.", "Monitoring starts now.")))
                    addView(tv(tr("المكالمات الفائتة الجديدة من دلوقتي بس هي اللي هتتبلغ.", "Only new missed calls from now on will be reported."), 18f, true))
                    addView(btn(tr("إنهاء وتشغيل المراقبة", "Finish and turn monitoring ON")) {
                        st.baseline = System.currentTimeMillis()   // BASELINE: nothing older than this moment is ever reported
                        st.monitoring = true; st.setupDone = true
                        MonitorService.start(this@MainActivity); CatchUpJob.schedule(this@MainActivity)
                        screen = "dash"; render()
                    })
                }
            }
            if (step > 0) addView(TextView(this@MainActivity).apply {
                text = tr("رجوع", "Back"); textSize = 16f; setPadding(0, dp(16), 0, dp(8)); setTextColor(Color.GRAY)
                setOnClickListener { step--; render() }
            })
        }
    }

    // ---------- shared form pieces ----------
    private var recipientFieldsCache: List<EditText> = emptyList()
    private fun draftFor(key: String, initial: List<String>): MutableList<String> {
        val d = draft
        if (d != null && draftScreen == key) { while (d.size < 4) d.add(""); return d }
        val fresh = (0 until 4).map { initial.getOrElse(it) { "" } }.toMutableList()
        draft = fresh; draftScreen = key
        return fresh
    }
    private fun recipientFields(parent: LinearLayout, key: String): List<EditText> {
        val d = draftFor(key, st.recipients)
        val l = (0 until 4).map { i ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val e = edit(tr("رقم ${i + 1}" + if (i == 0) " (لازم)" else " (اختياري)", "Number ${i + 1}" + if (i == 0) " (required)" else " (optional)"),
                d[i], InputType.TYPE_CLASS_PHONE)
            e.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            row.addView(e)
            val pick = Button(this).apply {
                text = tr("جهات الاتصال", "Contacts"); isAllCaps = false; textSize = 13f
                setOnClickListener { pickContact(i) }
            }
            row.addView(pick)
            parent.addView(row)
            e.addTextChangedListener(simpleWatcher { d[i] = it })
            e
        }
        recipientFieldsCache = l; return l
    }
    private var simSpinnerCache: Spinner? = null
    private var importantFieldsCache: List<EditText> = emptyList()
    private var importantDraft: List<String> = emptyList()
    private fun simSpinner(parent: LinearLayout): Spinner {
        val subs = Sims.subs(this)
        fun lab(slot: Int) = "SIM $slot" + (subs[slot]?.second?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
        val opts = listOf(tr("الشريحة الافتراضية للنظام", "System default"), lab(1), lab(2))
        parent.addView(tv(tr("إرسال الرسائل من:", "Send SMS from:"), 16f, true))
        val sel = (simDraft ?: st.sim).coerceIn(0, 2)
        val sp = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, opts)
            setSelection(sel)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, position: Int, id: Long) { simDraft = position }
                override fun onNothingSelected(p: AdapterView<*>?) { }
            }
        }
        parent.addView(sp); simSpinnerCache = sp; return sp
    }
    /** returns an error text, or null when saved */
    private fun saveRecipients(f: List<EditText>, sim: Spinner): String? {
        val nums = f.map { cleanNum(it.text.toString()) }.filter { it.isNotEmpty() }
        if (nums.isEmpty()) return tr("اكتب رقم واحد على الأقل.", "Enter at least one number.")
        for (n in nums) if (!validNum(n)) return tr("رقم غير صالح: $n", "Invalid number: $n")
        if (nums.toSet().size != nums.size) return tr("فيه رقم مكرر.", "A number is entered twice.")
        st.recipients = nums; st.sim = sim.selectedItemPosition; simDraft = st.sim
        return null
    }

    // ---------- pick a number from contacts ----------
    private fun pickContact(index: Int) {
        pickTargetIndex = index
        if (!Perms.has(this, Manifest.permission.READ_CONTACTS)) {
            toast(tr("لازم إذن جهات الاتصال عشان تختار رقم.", "Contacts permission is needed to pick a number."))
            askPerm(Manifest.permission.READ_CONTACTS)
            return
        }
        val pick = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        try { startActivityForResult(pick, RC_PICK_CONTACT) }
        catch (e: Exception) { showBuiltInPicker(index) }
    }
    public override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != RC_PICK_CONTACT) return
        if (resultCode != RESULT_OK) return
        val num = readPickedNumber(data?.data)
        if (num.isNullOrBlank()) { toast(tr("مقدرتش أقرأ الرقم من جهة الاتصال، اكتبه يدوي.", "Couldn't read a number from that contact, type it in.")); return }
        applyPicked(pickTargetIndex, num)
    }
    private fun readPickedNumber(uri: Uri?): String? {
        if (uri == null) return null
        return try {
            contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
                if (!c.moveToFirst()) null else {
                    val i = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (i >= 0) c.getString(i) else c.getString(0)
                }
            }
        } catch (e: Exception) { null }
    }
    private fun applyPicked(index: Int, number: String) {
        if (index in 10..14) {
            val k = index - 10
            val e = importantFieldsCache.getOrNull(k)
            if (e != null) { e.setText(number); e.setSelection(e.text.length) }
            else { importantDraft = importantDraft.toMutableList().also { while (it.size < 5) it.add(""); it[k] = number }; render() }
            return
        }
        if (index !in 0..3) return
        val d = draft ?: (0 until 4).map { st.recipients.getOrElse(it) { "" } }.toMutableList()
            .also { draft = it; draftScreen = if (st.setupDone) "settings" else "wizard" }
        while (d.size < 4) d.add("")
        d[index] = number
        val e = recipientFieldsCache.getOrNull(index)
        if (e != null) { e.setText(number); e.setSelection(e.text.length) } else render()
    }
    /** used only when the phone has no contacts app to answer ACTION_PICK */
    private fun loadContacts(): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        try {
            contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")?.use { c ->
                val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (c.moveToNext() && out.size < 2000) {
                    val num = if (pi >= 0) c.getString(pi) else null
                    if (num.isNullOrBlank()) continue
                    val nm = if (ni >= 0) (c.getString(ni) ?: num) else num
                    out.add(Pair(nm, num))
                }
            }
        } catch (e: Exception) { }
        return out
    }
    private fun showBuiltInPicker(index: Int) {
        val loading = ProgressDialog.show(this, "", tr("بجيب جهات الاتصال...", "Loading contacts..."), true, true)
        Runner.run {
            val list = loadContacts()
            ui.post {
                try { loading.dismiss() } catch (e: Exception) { }
                if (list.isEmpty()) { toast(tr("مفيش جهات اتصال بأرقام على الجهاز، اكتب الرقم يدوي.", "No contacts with numbers on this phone, type the number in.")); return@post }
                val search = EditText(this).apply { hint = tr("دوّر بالاسم أو الرقم", "Search name or number") }
                val lv = ListView(this)
                var shown = list
                val ad = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, ArrayList(shown.map { "${it.first} — ${it.second}" }))
                lv.adapter = ad
                fun refresh(q: String) {
                    shown = if (q.isBlank()) list else list.filter { it.first.contains(q, true) || it.second.contains(q) }
                    ad.clear(); ad.addAll(shown.map { "${it.first} — ${it.second}" }); ad.notifyDataSetChanged()
                }
                search.addTextChangedListener(simpleWatcher { refresh(it) })
                val box = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), 0)
                    addView(search); addView(lv)
                }
                val dlg = AlertDialog.Builder(this)
                    .setTitle(tr("اختار رقم من جهات الاتصال", "Pick a number from contacts"))
                    .setView(box)
                    .setNegativeButton(tr("إلغاء", "Cancel"), null)
                    .create()
                lv.setOnItemClickListener { _, _, pos, _ -> if (pos in shown.indices) { dlg.dismiss(); applyPicked(index, shown[pos].second) } }
                dlg.show()
            }
        }
    }

    // ---------- dashboard ----------
    private fun dashboard() {
        screen = "dash"
        page {
            val top = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(tv("Missed Call Alert", 22f, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
            top.addView(Button(this@MainActivity).apply { text = tr("الإعدادات", "Settings"); isAllCaps = false; setOnClickListener { screen = "settings"; render() } })
            addView(top)

            val c1 = card()
            val statusTv = tv("", 18f, true)
            val permTv = tv("", 14f)
            val sw = Switch(this@MainActivity).apply { text = tr("تشغيل المراقبة  ", "Monitoring  "); textSize = 18f; isChecked = st.monitoring }
            fun refresh() {
                val on = st.monitoring
                statusTv.text = if (on) tr("المراقبة شغالة", "Monitoring is ON") else tr("المراقبة متوقفة", "Monitoring is OFF")
                statusTv.setTextColor(if (on) Color.parseColor("#1B5E20") else Color.parseColor("#B71C1C"))
                val m = Perms.missing(this@MainActivity)
                permTv.text = if (m.isEmpty()) tr("كل الأذونات ممنوحة", "All permissions granted")
                else tr("أذونات ناقصة: ${m.size} - امنحها من إعدادات التطبيق", "Missing permissions: ${m.size} - grant them in App info")
            }
            sw.setOnCheckedChangeListener { _, on ->
                if (on == st.monitoring) return@setOnCheckedChangeListener
                if (on) {
                    if (!Perms.allGranted(this@MainActivity)) { sw.isChecked = false; toast(tr("امنح كل الأذونات الأول (إعدادات التطبيق).", "Grant all permissions first (App info).")); openAppSettings(); return@setOnCheckedChangeListener }
                    st.baseline = System.currentTimeMillis()  // calls missed while OFF are never reported
                    st.monitoring = true; st.diagAt = 0L; st.gapPending = ""; MonitorService.start(this@MainActivity); CatchUpJob.schedule(this@MainActivity)
                } else { st.monitoring = false; MonitorService.stop(this@MainActivity); CatchUpJob.cancel(this@MainActivity) }
                refresh()
            }
            c1.addView(sw); c1.addView(statusTv); c1.addView(permTv)
            if (st.monitoring) c1.addView(tv(tr("بيراقب المكالمات الفائتة بعد: ", "Watching missed calls after: ") +
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(st.baseline)), 13f, color = Color.GRAY))
            c1.addView(hint(tr("شغّله عشان التطبيق يبعت SMS لما تفوتك مكالمة.", "Turn on so the app sends an SMS when you miss a call.")))
            refresh(); addView(c1)
            addView(summaryCard())

            val c2 = card()
            c2.addView(tv(tr("بيتبعت التقرير إلى:", "Reports go to:"), 14f, color = Color.GRAY))
            for (r in st.recipients) c2.addView(tv(r, 17f))
            val subs = Sims.subs(this@MainActivity)
            val simName = when (st.sim) { 1, 2 -> "SIM ${st.sim}" + (subs[st.sim]?.second?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""); else -> tr("الشريحة الافتراضية", "System default SIM") }
            c2.addView(tv(tr("الشريحة: ", "SIM: ") + simName, 15f))
            addView(c2)

            // small test row
            val testRow = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val result = tv("", 13f)
            val tb = Button(this@MainActivity).apply { text = tr("إرسال تقرير تجريبي", "Send test report"); isAllCaps = false; textSize = 13f }
            testRow.addView(tb); addView(testRow); addView(result)
            tb.setOnClickListener { runTest(result) }

            addView(tv(tr("آخر التقارير", "Recent reports"), 18f, true).apply { setPadding(0, dp(12), 0, dp(4)) })
            val h = st.history()
            if (h.length() == 0) addView(tv(tr("لسه مفيش تقارير.", "No reports yet."), 14f, color = Color.GRAY))
            for (i in 0 until minOf(h.length(), 30)) {
                val e = h.getJSONObject(i)
                val c = card()
                val t = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(e.getLong("ts")))
                c.addView(tv(t + (if (e.optBoolean("test")) "  [TEST]" else ""), 13f, color = Color.GRAY))
                c.addView(tv(tr("المتصل: ", "Caller: ") + e.getString("caller"), 16f, true))
                val rs = e.getJSONArray("results")
                for (j in 0 until rs.length()) c.addView(tv(resultLine(rs.getJSONObject(j)), 14f))
                addView(c)
            }
            val adv = diagCard()
            adv.visibility = View.GONE
            addView(Button(this@MainActivity).apply {
                text = tr("متقدم ▼", "Advanced ▼"); isAllCaps = false
                setOnClickListener { val show = adv.visibility != View.VISIBLE; adv.visibility = if (show) View.VISIBLE else View.GONE
                    text = if (show) tr("متقدم ▲", "Advanced ▲") else tr("متقدم ▼", "Advanced ▼") }
            })
            addView(hint(tr("للفحص الفني فقط. مش لازم تفتحه.", "Technical checks only. You do not need to open it.")))
            addView(adv)
        }
    }
    private fun resultLine(r: org.json.JSONObject): String {
        val s = when (r.optString("status")) { "sent" -> tr("تم الإرسال ✔", "sent ✔"); "failed" -> tr("فشل ✖", "failed ✖"); "skipped" -> tr("اتخطّت", "skipped"); else -> tr("جاري الإرسال...", "sending...") }
        val why = r.optString("reason")
        if (r.optString("status") == "skipped") return s + if (why.isNotEmpty()) ": $why" else ""
        return r.getString("num") + ": " + s + if (why.isNotEmpty()) " ($why)" else ""
    }
    private fun runTest(out: TextView) {
        if (!Perms.has(this, Manifest.permission.SEND_SMS)) { out.text = tr("إذن الـ SMS غير ممنوح.", "SMS permission not granted."); return }
        if (st.recipients.isEmpty()) { out.text = tr("مفيش أرقام مستلمين.", "No recipients set."); return }
        val now = System.currentTimeMillis()
        val txt = "TEST: " + Tpl.render(st.template, st.owner, st.company, "Test caller", "+201000000000", now)
        out.text = tr("جاري الإرسال...", "Sending...")
        Runner.run {
            val eid = Reporter.send(applicationContext, txt, "Test caller +201000000000", true, now)
            var n = 0
            val r = object : Runnable {
                override fun run() {
                    val e = st.entry(eid) ?: return
                    val rs = e.getJSONArray("results")
                    out.text = (0 until rs.length()).joinToString("\n") { resultLine(rs.getJSONObject(it)) }
                    val pending = (0 until rs.length()).any { rs.getJSONObject(it).optString("status") == "queued" }
                    if (pending && n++ < 20) ui.postDelayed(this, 1000) else if (screen == "dash") ui.postDelayed({ if (screen == "dash") render() }, 500)
                }
            }
            poll = r; ui.post(r)
        }
    }

    private fun hint(t: String) = tv(t, 13f, color = Color.GRAY)
    private fun summaryCard(): LinearLayout {
        val c = card()
        val miss = Health.problems(this).toMutableList()
        if (!Perms.has(this, Manifest.permission.SEND_SMS)) miss.add("SEND_SMS")
        if (miss.isNotEmpty() && st.monitoring) {
            c.addView(tv(tr("⚠ تنبيه: فيه إذن مقفول (" + miss.joinToString("، ") + "). المكالمات الفائتة ممكن متتبلغش. افتح معلومات التطبيق وفعّله.",
                "⚠ Warning: a permission is off (" + miss.joinToString(", ") + "). Missed calls may not be reported. Open App info and turn it on."), 15f, true, Color.parseColor("#B71C1C")))
            c.addView(Button(this).apply { text = tr("افتح معلومات التطبيق", "Open App info"); isAllCaps = false; setOnClickListener { openAppSettings() } })
        } else if (!st.monitoring && st.setupDone) {
            c.addView(tv(tr("⚠ المراقبة متوقفة. مفيش رسايل هتتبعت.", "⚠ Monitoring is off. No SMS will be sent."), 15f, true, Color.parseColor("#B71C1C")))
        }
        if (st.warnAt > 0) c.addView(hint(tr("آخر تحذير اتبعت للمستلمين: ", "Last warning sent to recipients: ") + fmt(st.warnAt)))
        val sent = st.sentToday()
        val capLine = if (st.capOn) tr("رسايل النهاردة: $sent من ${st.capMax}", "SMS today: $sent of ${st.capMax}") else tr("رسايل النهاردة: $sent (من غير حد)", "SMS today: $sent (no limit)")
        c.addView(tv(capLine, 16f, true))
        if (st.capOn && sent + st.recipients.size > st.capMax)
            c.addView(tv(tr("وصلت الحد اليومي. الرسايل العادية واقفة لحد بكرة (الأرقام المهمة بتتبعت).", "Daily limit reached. Normal reports pause until tomorrow (important numbers still go)."), 14f, true, Color.parseColor("#B71C1C")))
        c.addView(hint(tr("الحد اليومي بيحميك من كتر الرسايل. تقدر تغيره من الإعدادات.", "The daily limit protects you from too many SMS. Change it in Settings.")))
        val hours = if (st.activeOn) Policy.hhmm(st.activeStart) + " - " + Policy.hhmm(st.activeEnd) else tr("طول اليوم", "All day")
        c.addView(tv(tr("وقت إرسال الرسايل: ", "Sending hours: ") + hours, 16f, true))
        c.addView(hint(tr("بره الوقت ده التطبيق مش بيبعت رسايل.", "Outside these hours the app sends no SMS.")))
        return c
    }

    // ---------- diagnostics ----------
    private fun fmt(ms: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
    private fun diagCard(): LinearLayout {
        val c = card()
        c.addView(tv(tr("تشخيص المراقبة", "Detection diagnostics"), 16f, true))
        val lines = StringBuilder()
        lines.append(tr("المراقبة: ", "Monitoring: ")).append(if (st.monitoring) "ON" else "OFF").append('\n')
        lines.append(tr("أذونات ناقصة: ", "Missing permissions: ")).append(Perms.missing(this).map { it.substringAfterLast('.') }.ifEmpty { listOf("none") }.joinToString()).append('\n')
        lines.append(tr("آخر فحص: ", "Last check: ")).append(if (st.diagAt == 0L) tr("لسه", "not yet") else fmt(st.diagAt) + " (" + st.diagSource + ")").append('\n')
        lines.append(tr("عدد الفحوصات: ", "Checks run: ")).append(st.diagChecks).append('\n')
        lines.append(tr("صفوف سجل المكالمات المقروءة: ", "Call-log rows read: ")).append(if (st.diagRows < 0) "-" else st.diagRows.toString()).append('\n')
        lines.append(tr("أحدث مكالمة في السجل: ", "Newest call-log row: ")).append(st.diagNewest.ifEmpty { "-" }).append('\n')
        lines.append(tr("مكالمات فائتة جديدة في آخر فحص: ", "New missed calls in last check: ")).append(st.diagFound)
        if (st.diagNote.isNotEmpty()) lines.append('\n').append(tr("ملاحظة: ", "Note: ")).append(st.diagNote)
        c.addView(tv(lines.toString(), 13f, color = Color.DKGRAY))
        val out = tv("", 13f)
        c.addView(btn(tr("افحص الآن", "Check now")) {
            out.text = tr("جاري الفحص...", "Checking...")
            val app = applicationContext
            Runner.run { Reporter.checkAndReport(app, "manual"); ui.post { if (screen == "dash") render() } }
        })
        c.addView(Button(this).apply { text = tr("تشغيل التشغيل التلقائي (شاومي)", "Open Autostart settings (Xiaomi)"); isAllCaps = false
            setOnClickListener { openAutostart() } })
        c.addView(Button(this).apply { text = tr("استثناء البطارية", "Battery: allow background"); isAllCaps = false
            setOnClickListener { openBattery() } })
        c.addView(out)
        return c
    }
    private fun openAutostart() {
        val tries = listOf(
            Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT)
        )
        for (i in tries) {
            try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); return } catch (e: Exception) { }
        }
        toast(tr("افتحها من: الإعدادات > التطبيقات > إدارة التطبيقات > Missed Call Alert > التشغيل التلقائي", "Open: Settings > Apps > Manage apps > Missed Call Alert > Autostart"))
        openAppSettings()
    }
    private fun openBattery() {
        try {
            val pm = getSystemService(PowerManager::class.java)
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))); return
            }
            toast(tr("الاستثناء مفعّل بالفعل. في شاومي اختار 'بدون قيود' من معلومات التطبيق > توفير البطارية.", "Already allowed. On Xiaomi also set 'No restrictions' in App info > Battery saver."))
            openAppSettings()
        } catch (e: Exception) { openAppSettings() }
    }

    // ---------- settings ----------
    private fun sectionTitle(t: String) = tv(t, 19f, true).apply { setPadding(0, dp(18), 0, 0) }
    private fun timeButton(initial: Int, onSet: (Int) -> Unit): Button {
        var cur = initial
        return Button(this).apply {
            text = Policy.hhmm(cur); isAllCaps = false; textSize = 18f
            setOnClickListener {
                android.app.TimePickerDialog(this@MainActivity, { _, h, m -> cur = h * 60 + m; text = Policy.hhmm(cur); onSet(cur) },
                    cur / 60, cur % 60, true).show()
            }
        }
    }
    private fun settings() {
        screen = "settings"
        page {
            addView(tv(tr("الإعدادات", "Settings"), 24f, true))
            addView(sectionTitle(tr("بياناتك", "Owner profile")))
            addView(hint(tr("اسمك بيظهر في الرسالة عشان اللي يستلمها يعرف المكالمة لمين.", "Your name appears in the SMS so the receiver knows whose call it was.")))
            val n = edit(tr("الاسم بالكامل", "Full name"), st.owner); val co = edit(tr("الشركة", "Company"), st.company)
            addView(n); addView(co)
            addView(sectionTitle(tr("أرقام المستلمين", "Recipient numbers")))
            addView(hint(tr("الأرقام اللي بيتبعتلها الرسالة (لحد 4). تقدر تختار من جهات الاتصال.", "Numbers that get the SMS (up to 4). You can pick from your contacts.")))
            val f = recipientFields(this, "settings")
            val simBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
            val sim = simSpinner(simBox)
            addView(simBox)
            addView(hint(tr("اختار الشريحة اللي هتبعت منها الرسايل.", "Choose the SIM the SMS is sent from.")))

            addView(sectionTitle(tr("نص الرسالة", "Message template")))
            addView(hint(tr("اكتب الرسالة. الكلمات بين الأقواس {} بتتبدل تلقائي: {owner} اسمك، {name} اسم المتصل، {number} رقمه، {time} الوقت.",
                "Write the SMS. Words in {} are filled in automatically: {owner} your name, {name} caller name, {number} number, {time} time.")))
            addView(tv("{owner} {company} {name} {number} {time} {date}", 13f, color = Color.GRAY))
            val t = edit("", st.template, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE).apply {
                gravity = Gravity.TOP or Gravity.START; minLines = 2
            }
            val prev = tv("", 15f); val cnt = tv("", 13f)
            fun upd() {
                val rendered = Tpl.render(t.text.toString(), n.text.toString(), co.text.toString(), tr("أحمد", "Ahmed"), "+201000000000", System.currentTimeMillis())
                val (chars, seg, uni) = Tpl.count(rendered)
                prev.text = tr("معاينة: ", "Preview: ") + rendered
                cnt.text = tr("$chars حرف، $seg رسالة SMS (${if (uni) "عربي/Unicode: 70 حرف للرسالة" else "إنجليزي: 160 حرف للرسالة"})",
                    "$chars chars, $seg SMS segment(s) (${if (uni) "Unicode/Arabic: 70 per segment" else "GSM: 160 per segment"})")
                if (seg > 1) { cnt.append(tr("\nتحذير: الرسالة أطول من SMS واحدة وهتتحاسب أكتر.", "\nWarning: longer than one SMS segment, it costs more.")); cnt.setTextColor(Color.parseColor("#B71C1C")) }
                else cnt.setTextColor(Color.GRAY)
            }
            val w = object : TextWatcher { override fun afterTextChanged(s: Editable?) { upd() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {} }
            t.addTextChangedListener(w); n.addTextChangedListener(w); co.addTextChangedListener(w)
            addView(t); addView(prev); addView(cnt); upd()

            // ---- one simple section for all the new options ----
            addView(sectionTitle(tr("خيارات الإرسال", "Sending options")))
            var aStart = st.activeStart; var aEnd = st.activeEnd
            val actSw = Switch(this@MainActivity).apply { text = tr("ابعت في ساعات العمل بس  ", "Send only during working hours  "); textSize = 16f; isChecked = st.activeOn }
            addView(actSw)
            addView(hint(tr("بره الوقت ده مفيش رسايل بتتبعت (المكالمات اللي بره الوقت مش بتتبلغ بعدين).", "Outside this time no SMS is sent (calls outside it are not reported later).")))
            val timeRow = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            timeRow.addView(tv(tr("من ", "From "), 16f))
            timeRow.addView(timeButton(aStart) { aStart = it })
            timeRow.addView(tv(tr(" إلى ", " to "), 16f))
            timeRow.addView(timeButton(aEnd) { aEnd = it })
            addView(timeRow)
            val mergeSw = Switch(this@MainActivity).apply { text = tr("اجمع المكالمات المتكررة  ", "Merge repeated calls  "); textSize = 16f; isChecked = st.mergeOn }
            addView(mergeSw.also { (it.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = dp(12) })
            addView(hint(tr("لو نفس الرقم رن أكتر من مرة خلال 5 دقايق، بتتبعت رسالة واحدة بس.", "If the same number calls several times within 5 minutes, only one SMS is sent.")))
            val capSw = Switch(this@MainActivity).apply { text = tr("حد أقصى للرسايل في اليوم  ", "Daily SMS limit  "); textSize = 16f; isChecked = st.capOn }
            addView(capSw)
            val capEd = edit(tr("عدد الرسايل", "Number of SMS"), st.capMax.toString(), InputType.TYPE_CLASS_NUMBER)
            addView(capEd)
            addView(hint(tr("لما العدد يخلص التطبيق بيبطل يبعت لحد بكرة. كل رقم مستلم بيتحسب رسالة.", "When it is used up the app stops sending until tomorrow. Each recipient counts as one SMS.")))

            addView(tv(tr("الأرقام المهمة", "Important numbers"), 17f, true).apply { setPadding(0, dp(12), 0, 0) })
            addView(hint(tr("مكالمة من الأرقام دي بتتبعت فورًا وعليها كلمة [مهم] ومش بتتجمع ولا بتتوقف بالحد اليومي.", "Calls from these numbers are sent right away marked [IMPORTANT], never merged, and not stopped by the daily limit.")))
            val impInit = (if (importantDraft.isNotEmpty()) importantDraft else st.important).let { l -> (0 until 5).map { l.getOrElse(it) { "" } } }
            val impFields = (0 until 5).map { i ->
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val e = edit(tr("رقم مهم ${i + 1}", "Important number ${i + 1}"), impInit[i], InputType.TYPE_CLASS_PHONE)
                e.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                row.addView(e)
                row.addView(Button(this@MainActivity).apply { text = tr("جهات الاتصال", "Contacts"); isAllCaps = false; textSize = 13f
                    setOnClickListener { pickContact(10 + i) } })
                addView(row); e
            }
            importantFieldsCache = impFields
            impFields.forEachIndexed { i, e -> e.addTextChangedListener(simpleWatcher { v -> importantDraft = impFields.mapIndexed { j, x -> if (j == i) v else x.text.toString() } }) }

            addView(sectionTitle(tr("اللغة", "Language")))
            val lang = Spinner(this@MainActivity).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("العربية", "English")); setSelection(if (st.lang == "ar") 0 else 1) }
            addView(lang)
            addView(hint(tr("لغة التطبيق ولغة رسايل التنبيه.", "App language and the language of warning SMS.")))
            val err = tv("", 14f, color = Color.RED); addView(err)
            addView(btn(tr("حفظ", "Save")) {
                if (n.text.isBlank() || co.text.isBlank()) { err.text = tr("الاسم والشركة لازم.", "Name and company are required."); return@btn }
                if (t.text.isBlank()) { err.text = tr("نص الرسالة فاضي.", "Template is empty."); return@btn }
                val cap = capEd.text.toString().trim().toIntOrNull()
                if (capSw.isChecked && (cap == null || cap < 1 || cap > 1000)) { err.text = tr("الحد اليومي لازم يكون رقم من 1 لـ 1000.", "Daily limit must be a number from 1 to 1000."); return@btn }
                val imps = impFields.map { cleanNum(it.text.toString()) }.filter { it.isNotEmpty() }
                for (x in imps) if (!validNum(x)) { err.text = tr("رقم مهم غير صالح: $x", "Invalid important number: $x"); return@btn }
                val e = saveRecipients(f, sim)
                if (e != null) { err.text = e; return@btn }
                st.owner = n.text.toString().trim(); st.company = co.text.toString().trim(); st.template = t.text.toString()
                st.lang = if (lang.selectedItemPosition == 0) "ar" else "en"
                st.activeOn = actSw.isChecked; st.activeStart = aStart; st.activeEnd = aEnd
                st.mergeOn = mergeSw.isChecked; st.capOn = capSw.isChecked
                if (cap != null && cap in 1..1000) st.capMax = cap
                st.important = imps.distinct()
                reporter.report(st.owner, st.company)
                if (st.monitoring) MonitorService.start(this@MainActivity)
                draft = null; importantDraft = emptyList()
                toast(tr("اتحفظ", "Saved")); screen = "dash"; render()
            })
            addView(TextView(this@MainActivity).apply { text = tr("رجوع", "Back"); textSize = 16f; setPadding(0, dp(16), 0, dp(8)); setTextColor(Color.GRAY)
                setOnClickListener { importantDraft = emptyList(); screen = "dash"; render() } })
        }
    }
}
