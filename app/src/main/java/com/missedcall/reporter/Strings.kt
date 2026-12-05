package com.missedcall.reporter

/**
 * Every user-facing text of the app lives here, in Arabic and English side by side.
 * To change a wording or add a text, edit this file only. Screens never contain literal user text.
 * Create one with Strings(Store.lang == "ar").
 */
class Strings(val ar: Boolean) {
    private fun t(a: String, e: String) = if (ar) a else e

    // ---------- general ----------
    val appName = "Missed Call Alert"
    val settings = t("الإعدادات", "Settings")
    val back = t("رجوع", "Back")
    val next = t("التالي", "Next")
    val start = t("ابدأ", "Start")
    val save = t("حفظ", "Save")
    val saved = t("اتحفظ", "Saved")
    val cancel = t("إلغاء", "Cancel")
    val copy = t("نسخ", "Copy")
    // ---------- terms ----------
    val termsTitle = t("الشروط والأحكام", "Terms & conditions")
    val termsCheck = t("قريت الشروط والأحكام وموافق عليها", "I have read and agree to the terms")
    val termsAccept = t("موافق", "Agree")
    val termsMustAccept = t("لازم توافق على الشروط عشان تكمل.", "You need to agree to the terms to continue.")
    val removeNumber = t("شيل الرقم", "Remove number")
    val copied = t("اتنسخ", "Copied")
    val advanced = t("متقدم", "Advanced")
    val required = t("لازم", "required")
    val optional = t("اختياري", "optional")

    // ---------- status card ----------
    val monitoringSwitch = t("تشغيل المراقبة", "Monitoring")
    fun ago(min: Long) = if (min <= 0) t("دلوقتي", "just now") else t("من $min دقيقة", "$min min ago")
    fun statusGreen(min: Long) = t("شغال، آخر فحص ${ago(min)}", "Working, last check ${ago(min)}")
    val statusAmber = t("شغال بس ممكن يقف", "Working but may stop")
    val statusOff = t("المراقبة متوقفة", "Monitoring is off")
    val statusPermission = t("فيه إذن ناقص", "A permission is missing")
    val statusOffDetail = t("مفيش رسايل هتتبعت.", "No SMS will be sent.")
    val batteryDetail = t("البطارية مقيّدة، والموبايل ممكن يقفل التطبيق.", "Battery is restricted, the phone may close the app.")
    fun staleDetail(min: Long?) =
        if (min == null) t("لسه مفيش فحص اتسجل.", "No check recorded yet.") else t("مفيش فحص من $min دقيقة.", "No check for $min min.")
    fun missingDetail(names: List<String>) = t("ناقص: ", "Missing: ") + names.joinToString(t("، ", ", "))
    val fixTurnOn = t("شغّل المراقبة", "Turn monitoring on")
    val fixGrant = t("امنح الأذونات", "Grant permissions")
    val fixBattery = t("البطارية: بدون قيود", "Battery: no restrictions")
    val fixCheck = t("افحص الآن", "Check now")

    // ---------- permissions ----------
    fun permName(raw: String): String = when (raw.substringAfterLast('.')) {
        "SEND_SMS" -> t("إرسال الرسائل", "Send SMS")
        "READ_CALL_LOG" -> t("سجل المكالمات", "Call log")
        "READ_PHONE_STATE" -> t("حالة الهاتف والشرائح", "Phone and SIM state")
        "READ_CONTACTS" -> t("جهات الاتصال", "Contacts")
        "POST_NOTIFICATIONS" -> t("الإشعارات", "Notifications")
        else -> raw.substringAfterLast('.')
    }
    val permsTitle = t("الأذونات", "Permissions")
    val permsIntro = t("التطبيق محتاج الأذونات دي عشان يشوف المكالمات ويبعت الرسايل.", "The app needs these permissions to see calls and send messages.")
    val grantAll = t("امنح كل الأذونات", "Grant all permissions")
    val permsFirst = t("امنح الأذونات الأول.", "Grant the permissions first.")
    val restrictedTitle = t("إذن الرسايل اترفض", "SMS permission was refused")
    val restrictedHelp = t(
        "اقفل التطبيق، اضغط مطولًا على أيقونته، اختار معلومات التطبيق، اضغط النقط التلاتة فوق، اختار \"السماح بالإعدادات المقيدة\"، وارجع اضغط \"امنح كل الأذونات\".",
        "Close this app, long-press its icon, tap App info, tap the three dots at the top, choose \"Allow restricted settings\", then come back and tap \"Grant all permissions\".")
    val openAppInfo = t("افتح معلومات التطبيق", "Open App info")
    val batteryRecommended = t("عدم تقييد البطارية (موصى به)", "Unrestricted battery use (recommended)")
    val batterySettings = t("افتح إعدادات البطارية", "Open battery settings")

    // ---------- first run ----------
    fun stepOf(n: Int, total: Int) = t("الإعداد - خطوة $n من $total", "Setup - step $n of $total")
    val introText = t(
        "لو فاتتك مكالمة، التطبيق بيبعت SMS تلقائي بتفاصيلها لحد تحدده (لحد 4 أرقام)، من غير ما تلمس الموبايل. بيراقب المكالمات الجديدة بس من بعد ما تخلص الإعداد.",
        "When you miss a call, the app automatically sends an SMS about it to up to 4 numbers you choose, without touching this phone. It only watches new calls from the moment setup ends.")
    val profileTitle = t("بياناتك", "Your details")
    val profileIntro = t("اسمك بيظهر في كل تقرير عشان المستلم يعرف إن المكالمة كانت ليك.", "Your name appears in every report so the receiver knows the call was for you.")
    val nameRequired = t("اكتب الاسم والشركة.", "Name and company are required.")
    val xiaomiTitle = t("إعدادات شاومي (لازم)", "Xiaomi settings (required)")
    val xiaomiIntro = t(
        "شاومي بتقفل التطبيقات في الخلفية. من غير الخطوتين دول التطبيق ممكن يقف ومتوصلكش تقارير. اضغط الزرارين وفعّل الاتنين.",
        "Xiaomi closes background apps. Without these two steps the app can stop and reports may not arrive. Tap both buttons and turn both on.")
    val autostartBtn = t("1. التشغيل التلقائي (Autostart)", "1. Autostart")
    val batteryBtn = t("2. البطارية: بدون قيود", "2. Battery: no restrictions")
    val batteryHow = t("اختار \"بدون قيود\" (No restrictions).", "Choose \"No restrictions\".")
    val doneMark = t("تمام", "Done")
    val xiaomiFirst = t("اضغط الزرارين الأول.", "Tap both buttons first.")
    val recipientsStepTitle = t("الأرقام والشريحة", "Recipients and SIM")
    val finishTitle = t("جاهز", "All set")
    val finishLine1 = t("المكالمات الفائتة الجديدة من دلوقتي بس هي اللي هتتبلغ.", "Only new missed calls from now on will be reported.")
    fun finishTest(numbers: String) = t("هنبعت رسالة تجربة دلوقتي لـ: $numbers", "We will now send a test SMS to: $numbers")
    val finishBtn = t("إنهاء وتشغيل المراقبة", "Finish and turn monitoring on")

    // ---------- recipients ----------
    val recipientsLabel = t("الأرقام اللي هتستلم التقرير", "Numbers that will receive the report")
    val importantLabel = t("الأرقام المهمة", "Important numbers")
    val addAnother = t("+ رقم تاني", "+ Add another number")
    val contactsIcon = t("جهات الاتصال", "Contacts")
    fun numberHint(i: Int, first: Boolean) = t("رقم $i", "Number $i") + " (" + (if (first) required else optional) + ")"
    fun importantHint(i: Int) = t("رقم مهم $i", "Important number $i")
    val errEmpty = t("اكتب رقم واحد على الأقل.", "Enter at least one number.")
    val errInvalid = t("الرقم غير صالح.", "This number is not valid.")
    val errDuplicate = t("الرقم ده مكرر.", "This number is entered twice.")
    val simLabel = t("إرسال الرسائل من:", "Send SMS from:")
    val simDefault = t("الشريحة الافتراضية للنظام", "System default")
    fun simName(slot: Int, carrier: String) = "SIM $slot" + if (carrier.isNotBlank()) " ($carrier)" else ""
    fun simLine(name: String) = t("الشريحة: $name", "SIM: $name")
    val simDefaultShort = t("الشريحة الافتراضية", "System default SIM")
    val contactsNeedPermission = t("لازم إذن جهات الاتصال عشان تختار رقم.", "Contacts permission is needed to pick a number.")
    val contactReadFail = t("مقدرتش أقرأ الرقم من جهة الاتصال، اكتبه يدوي.", "Couldn't read a number from that contact, type it in.")
    val contactsLoading = t("بجيب جهات الاتصال...", "Loading contacts...")
    val contactsNone = t("مفيش جهات اتصال بأرقام على الجهاز، اكتب الرقم يدوي.", "No contacts with numbers on this phone, type the number in.")
    val contactsSearch = t("دوّر بالاسم أو الرقم", "Search name or number")
    val contactsPickTitle = t("اختار رقم من جهات الاتصال", "Pick a number from contacts")

    // ---------- dashboard ----------
    val testBtn = t("إرسال تقرير تجريبي", "Send test report")
    val testSending = t("جاري الإرسال...", "Sending...")
    val smsNotGranted = t("إذن الـ SMS غير ممنوح.", "SMS permission not granted.")
    val noRecipients = t("مفيش أرقام مستلمين.", "No recipients set.")
    val testPrefix = t("تجربة: ", "TEST: ")
    val testCaller = t("متصل تجريبي", "Test caller")
    val recentReports = t("آخر التقارير", "Recent reports")
    val noReports = t("لسه مفيش تقارير.", "No reports yet.")
    val showMore = t("عرض المزيد", "Show more")
    val today = t("النهاردة", "Today")
    val yesterday = t("امبارح", "Yesterday")
    val testTag = t("تجربة", "Test")
    fun summaryLine(sent: Int, cap: Int?, hours: String): String =
        (if (cap != null) t("رسايل النهاردة: $sent من $cap", "SMS today: $sent of $cap") else t("رسايل النهاردة: $sent", "SMS today: $sent")) + "  ·  " + hours
    val hoursAllDay = t("طول اليوم", "All day")
    val limitReached = t("وصلت الحد اليومي", "Daily limit reached")

    // ---------- history ----------
    val retry = t("إعادة المحاولة", "Retry")
    val deliverySent = t("تم الإرسال", "Sent")
    val deliveryFailed = t("فشل", "Failed")
    val deliverySkipped = t("اتخطّت", "Skipped")
    val deliveryPending = t("جاري الإرسال...", "Sending...")
    val failSecurity = t("الإذن مش ممنوح للتطبيق", "Permission is not granted to the app")
    fun failUnknownCode(code: String) = t("خطأ غير معروف في الإرسال (كود $code)", "error $code")
    fun failTechnical(raw: String) = t("خطأ تقني: $raw", raw)
    val failGeneric = t("فشل الإرسال من الشريحة", "generic failure")
    val failRadioOff = t("الشبكة مقفولة أو وضع الطيران شغال", "radio off / airplane mode")
    val failNullPdu = t("الرسالة غير صالحة", "invalid message")
    val failNoService = t("مفيش شبكة", "no network service")
    val failLimit = t("الشريحة وصلت حد الرسايل", "SMS limit exceeded")
    fun simMissingNote(slot: Int) = t("الشريحة $slot مش موجودة، اتبعت من الشريحة الافتراضية", "SIM $slot not found, default SIM used")
    val skipOutside = t("خارج ساعات العمل، مفيش رسالة", "outside active hours, no SMS")
    val skipMerged = t("اتجمعت مع رسالة المكالمة السابقة من نفس الرقم", "merged with the previous report from this number")
    val skipCap = t("وصلت الحد اليومي للرسائل، مفيش رسالة", "daily SMS limit reached, no SMS")

    /** Turns a stored reason (written in either language, or a raw error) into the current language. */
    fun reason(raw: String): String {
        if (raw.isEmpty()) return ""
        for (get in KNOWN) if (raw == get(AR) || raw == get(EN)) return get(this)
        Regex("^SIM (\\d) not found, default SIM used$").find(raw)?.let { return simMissingNote(it.groupValues[1].toInt()) }
        Regex("^error (-?\\d+)$").find(raw)?.let { return failUnknownCode(it.groupValues[1]) }
        if (raw.startsWith("SecurityException")) return failSecurity
        return failTechnical(raw)
    }

    // ---------- Android-side texts (SMS body parts, notification) ----------
    val unknownNumber = t("رقم غير معروف", "Unknown number")
    fun calledTimes(n: Int) = t(" (اتصل $n مرات)", " (called $n times)")
    val importantTag = t("[مهم] ", "[IMPORTANT] ")
    val systemWarningCaller = t("تحذير النظام", "System warning")
    fun warningPrefix(who: String) = t("تحذير Missed Call Alert ($who): ", "Missed Call Alert warning ($who): ")
    fun warnPermOff(names: List<String>) =
        t("تم إيقاف إذن (" + names.joinToString("، ") + ") فالمكالمات الفائتة ممكن متتبلغش",
            "permission turned off (" + names.joinToString(", ") + "), missed calls may NOT be reported")
    fun warnGap(hours: Long) = t("المراقبة كانت واقفة حوالي $hours ساعة", "monitoring was not running for about $hours h")
    val warnJoin = t("، ", "; ")
    val notifChannel = t("المراقبة", "Monitoring")
    val notifTitle = t("Missed Call Alert يعمل", "Missed Call Alert is running")
    val notifText = t("المكالمات الفائتة الجديدة بتتبلغ بالـ SMS", "New missed calls are reported by SMS")

    // ---------- settings ----------
    val languageTitle = t("اللغة", "Language")
    val themeTitle = t("المظهر", "Appearance")
    val themeSystem = t("النظام", "System")
    val themeLight = t("فاتح", "Light")
    val themeDark = t("غامق", "Dark")
    val ownerHint = t("الاسم", "Name")
    val phoneHint = t("رقمك (اختياري)", "Your phone number (optional)")
    val companyLabel = t("الشركة", "Company")
    val companyOtherOption = t("شركة تانية", "Another company")
    val companyOtherHint = t("اكتب اسم الشركة", "Type the company name")
    val companyPick = t("اختار الشركة", "Choose a company")
    val errName = t("اكتب الاسم.", "Enter your name.")
    val errCompany = t("اختار الشركة أو اكتب اسمها.", "Choose a company or type its name.")
    val errPhone = t("رقمك غير صالح.", "Your number is not valid.")
    val templateTitle = t("نص الرسالة", "Message template")
    val templateError = t("نص الرسالة فاضي.", "Template is empty.")
    fun preview(text: String) = t("معاينة: ", "Preview: ") + text
    val previewTooLong = t("تحذير: الرسالة أطول من SMS واحدة وهتتحاسب أكتر.", "Warning: longer than one SMS, it costs more.")
    val previewName = t("أحمد", "Ahmed")
    val sendingOptions = t("خيارات الإرسال", "Sending options")
    val activeSwitch = t("ابعت في ساعات العمل بس", "Send only during working hours")
    val activeHint = t("بره الوقت ده مفيش رسايل بتتبعت (المكالمات اللي بره الوقت مش بتتبلغ بعدين).", "Outside this time no SMS is sent (calls outside it are not reported later).")
    val from = t("من", "From")
    val to = t("إلى", "to")
    val mergeSwitch = t("اجمع المكالمات المتكررة", "Merge repeated calls")
    val mergeHint = t("لو نفس الرقم رن أكتر من مرة خلال 5 دقايق، بتتبعت رسالة واحدة بس.", "If the same number calls several times within 5 minutes, only one SMS is sent.")
    val capSwitch = t("حد أقصى للرسايل في اليوم", "Daily SMS limit")
    val capHint = t("لما العدد يخلص التطبيق بيبطل يبعت لحد بكرة. كل رقم مستلم بيتحسب رسالة.", "When it is used up the app stops sending until tomorrow. Each recipient counts as one SMS.")
    val capCountHint = t("عدد الرسايل", "Number of SMS")
    val errCap = t("الحد اليومي لازم يكون رقم من 1 لـ 1000.", "Daily limit must be a number from 1 to 1000.")
    val importantHelp = t(
        "مكالمة من الأرقام دي بتتبعت فورًا وعليها كلمة [مهم] ومش بتتجمع ولا بتتوقف بالحد اليومي.",
        "Calls from these numbers are sent right away marked [IMPORTANT], never merged, and not stopped by the daily limit.")
    val discardTitle = t("تجاهل التغييرات؟", "Discard changes?")
    val discardText = t("فيه تعديلات لسه متحفظتش.", "You have changes that are not saved.")
    val discard = t("تجاهل", "Discard")
    val keepEditing = t("كمّل تعديل", "Keep editing")

    // ---------- diagnostics ----------
    val diagTitle = t("تشخيص المراقبة", "Detection diagnostics")
    val on = t("شغالة", "ON")
    val off = t("متوقفة", "OFF")
    val none = t("مفيش", "none")
    val diagMonitoring = t("المراقبة: ", "Monitoring: ")
    val diagMissing = t("أذونات ناقصة: ", "Missing permissions: ")
    val diagLastCheck = t("آخر فحص: ", "Last check: ")
    val diagNever = t("لسه", "not yet")
    val diagChecks = t("عدد الفحوصات: ", "Checks run: ")
    val diagRows = t("صفوف سجل المكالمات المقروءة: ", "Call-log rows read: ")
    val diagNewest = t("أحدث مكالمة في السجل: ", "Newest call-log row: ")
    val diagFound = t("مكالمات فائتة جديدة في آخر فحص: ", "New missed calls in last check: ")
    val diagNoteLabel = t("ملاحظة: ", "Note: ")
    val diagWatching = t("بيراقب المكالمات الفائتة بعد: ", "Watching missed calls after: ")
    val diagWarning = t("آخر تحذير اتبعت للمستلمين: ", "Last warning sent to recipients: ")
    val checkNow = t("افحص الآن", "Check now")
    val checking = t("جاري الفحص...", "Checking...")
    val autostartOpen = t("التشغيل التلقائي (شاومي)", "Autostart settings (Xiaomi)")
    val batteryOpen = t("البطارية: بدون قيود", "Battery: no restrictions")
    val autostartManual = t("افتحها من: الإعدادات > التطبيقات > إدارة التطبيقات > Missed Call Alert > التشغيل التلقائي", "Open: Settings > Apps > Manage apps > Missed Call Alert > Autostart")
    val batteryManual = t("الاستثناء مفعّل بالفعل. في شاومي اختار \"بدون قيود\" من معلومات التطبيق > توفير البطارية.", "Already allowed. On Xiaomi also set \"No restrictions\" in App info > Battery saver.")

    /** Diagnostics notes written by the detector in English, shown in the current language. */
    fun diagNote(raw: String): String = when {
        raw.isEmpty() -> ""
        raw == "monitoring is OFF" -> t("المراقبة متوقفة", raw)
        raw == "no baseline" -> t("لسه مفيش نقطة بداية", raw)
        raw.endsWith(" not granted") -> t("الإذن ناقص: ", "Permission missing: ") + permName(raw.removeSuffix(" not granted"))
        raw.startsWith("call log query returned null") -> t("الموبايل رفض قراءة سجل المكالمات", raw)
        raw.startsWith("0 call-log rows visible") -> t("السجل فاضي أو الموبايل مخبيه عن التطبيق", raw)
        raw.startsWith("SecurityException") -> t("الإذن مش ممنوح: ", raw.substringBefore(":") + ": ") + raw.substringAfter(": ", "")
        else -> raw
    }
    fun diagSource(raw: String): String = when (raw) {
        "app-open" -> t("فتح التطبيق", raw)
        "tick" -> t("فحص دوري", raw)
        "observer" -> t("تغيير في السجل", raw)
        "call-ended" -> t("انتهاء مكالمة", raw)
        "boot" -> t("تشغيل الموبايل", raw)
        "job" -> t("مهمة دورية", raw)
        "manual" -> t("يدوي", raw)
        else -> raw
    }

    companion object {
        val AR by lazy { Strings(true) }
        val EN by lazy { Strings(false) }
        private val KNOWN: List<(Strings) -> String> = listOf(
            { it.failGeneric }, { it.failRadioOff }, { it.failNullPdu }, { it.failNoService }, { it.failLimit },
            { it.skipOutside }, { it.skipMerged }, { it.skipCap }
        )
    }
}
