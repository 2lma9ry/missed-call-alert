package com.missedcall.reporter

/**
 * Every user-facing text of the app lives here, in Arabic, English and French side by side.
 * To change a wording or add a text, edit this file only. Screens never contain literal user text.
 * Create one with Strings(store.lang); [lang] is "ar" (default), "en" or "fr".
 */
class Strings(val lang: String = AR_CODE) {
    /** True when the current language is Arabic, which the few right-to-left decisions read. */
    val ar: Boolean get() = lang == AR_CODE

    /** Picks the text for the current language. Arabic is the fallback for an unknown code. */
    private fun t(a: String, e: String, f: String) = when (lang) {
        EN_CODE -> e
        FR_CODE -> f
        else -> a
    }

    // ---------- general ----------
    val appName = "Missed Call Alert"
    val settings = t("الإعدادات", "Settings", "Paramètres")
    val back = t("رجوع", "Back", "Retour")
    val next = t("التالي", "Next", "Suivant")
    val start = t("ابدأ", "Start", "Commencer")
    val save = t("حفظ", "Save", "Enregistrer")
    val saved = t("اتحفظ", "Saved", "Enregistré")
    val cancel = t("إلغاء", "Cancel", "Annuler")
    val copy = t("نسخ", "Copy", "Copier")
    // ---------- terms ----------
    val termsTitle = t("الشروط والأحكام", "Terms & conditions", "Conditions d'utilisation")
    val termsCheck = t("قريت الشروط والأحكام وموافق عليها", "I have read and agree to the terms", "J'ai lu et j'accepte les conditions d'utilisation")
    val termsAccept = t("موافق", "Agree", "J'accepte")
    val termsMustAccept = t("لازم توافق على الشروط عشان تكمل.", "You need to agree to the terms to continue.", "Vous devez accepter les conditions pour continuer.")
    val removeNumber = t("شيل الرقم", "Remove number", "Retirer le numéro")
    val copied = t("اتنسخ", "Copied", "Copié")
    val advanced = t("متقدم", "Advanced", "Avancé")
    val required = t("لازم", "required", "obligatoire")
    val optional = t("اختياري", "optional", "facultatif")

    // ---------- status card ----------
    val monitoringSwitch = t("تشغيل المراقبة", "Monitoring", "Surveillance")
    fun ago(min: Long) = if (min <= 0) t("دلوقتي", "just now", "à l'instant") else t("من $min دقيقة", "$min min ago", "il y a $min min")
    fun statusGreen(min: Long) = t("شغال، آخر فحص ${ago(min)}", "Working, last check ${ago(min)}", "En marche, dernier contrôle ${ago(min)}")
    val statusAmber = t("شغال بس ممكن يقف", "Working but may stop", "En marche mais peut s'arrêter")
    val statusOff = t("المراقبة متوقفة", "Monitoring is off", "La surveillance est désactivée")
    val statusPermission = t("فيه إذن ناقص", "A permission is missing", "Une autorisation manque")
    val statusOffDetail = t("مفيش رسايل هتتبعت.", "No SMS will be sent.", "Aucun SMS ne sera envoyé.")
    val batteryDetail = t("البطارية مقيّدة، والموبايل ممكن يقفل التطبيق.", "Battery is restricted, the phone may close the app.", "La batterie est restreinte, le téléphone peut fermer l'application.")
    fun staleDetail(min: Long?) =
        if (min == null) t("لسه مفيش فحص اتسجل.", "No check recorded yet.", "Aucun contrôle enregistré pour l'instant.")
        else t("مفيش فحص من $min دقيقة.", "No check for $min min.", "Aucun contrôle depuis $min min.")
    fun missingDetail(names: List<String>) = t("ناقص: ", "Missing: ", "Manquant : ") + names.joinToString(t("، ", ", ", ", "))
    val fixTurnOn = t("شغّل المراقبة", "Turn monitoring on", "Activer la surveillance")
    val fixGrant = t("امنح الأذونات", "Grant permissions", "Accorder les autorisations")
    val fixBattery = t("البطارية: بدون قيود", "Battery: no restrictions", "Batterie : sans restrictions")
    val fixCheck = t("افحص الآن", "Check now", "Vérifier maintenant")

    // ---------- permissions ----------
    fun permName(raw: String): String = when (raw.substringAfterLast('.')) {
        "SEND_SMS" -> t("إرسال الرسائل", "Send SMS", "Envoyer des SMS")
        "RECEIVE_SMS" -> t("استقبال الرسائل", "Receive SMS", "Recevoir des SMS")
        "READ_CALL_LOG" -> t("سجل المكالمات", "Call log", "Journal d'appels")
        "READ_PHONE_STATE" -> t("حالة الهاتف والشرائح", "Phone and SIM state", "État du téléphone et des SIM")
        "READ_CONTACTS" -> t("جهات الاتصال", "Contacts", "Contacts")
        "POST_NOTIFICATIONS" -> t("الإشعارات", "Notifications", "Notifications")
        else -> raw.substringAfterLast('.')
    }
    val permsTitle = t("الأذونات", "Permissions", "Autorisations")
    val permsIntro = t("التطبيق محتاج الأذونات دي عشان يشوف المكالمات ويبعت الرسايل.", "The app needs these permissions to see calls and send messages.", "L'application a besoin de ces autorisations pour voir les appels et envoyer des messages.")
    val grantAll = t("امنح كل الأذونات", "Grant all permissions", "Accorder toutes les autorisations")
    val permsFirst = t("امنح الأذونات الأول.", "Grant the permissions first.", "Accordez d'abord les autorisations.")
    val restrictedTitle = t("إذن الرسايل اترفض", "SMS permission was refused", "L'autorisation SMS a été refusée")
    val restrictedHelp = t(
        "اقفل التطبيق، اضغط مطولًا على أيقونته، اختار معلومات التطبيق، اضغط النقط التلاتة فوق، اختار \"السماح بالإعدادات المقيدة\"، وارجع اضغط \"امنح كل الأذونات\".",
        "Close this app, long-press its icon, tap App info, tap the three dots at the top, choose \"Allow restricted settings\", then come back and tap \"Grant all permissions\".",
        "Fermez cette application, appuyez longuement sur son icône, ouvrez Infos de l'app, appuyez sur les trois points en haut, choisissez « Autoriser les paramètres restreints », puis revenez et appuyez sur « Accorder toutes les autorisations ».")
    val openAppInfo = t("افتح معلومات التطبيق", "Open App info", "Ouvrir Infos de l'app")
    val batteryRecommended = t("عدم تقييد البطارية (موصى به)", "Unrestricted battery use (recommended)", "Batterie sans restriction (recommandé)")
    val batterySettings = t("افتح إعدادات البطارية", "Open battery settings", "Ouvrir les réglages de batterie")

    // ---------- first run ----------
    fun stepOf(n: Int, total: Int) = t("الإعداد - خطوة $n من $total", "Setup - step $n of $total", "Configuration - étape $n sur $total")
    val introText = t(
        "لو فاتتك مكالمة، التطبيق بيبعت SMS تلقائي بتفاصيلها لحد تحدده (لحد 4 أرقام)، من غير ما تلمس الموبايل. بيراقب المكالمات الجديدة بس من بعد ما تخلص الإعداد.",
        "When you miss a call, the app automatically sends an SMS about it to up to 4 numbers you choose, without touching this phone. It only watches new calls from the moment setup ends.",
        "Quand vous manquez un appel, l'application envoie automatiquement un SMS aux numéros que vous choisissez (4 au maximum), sans toucher au téléphone. Elle ne surveille que les nouveaux appels à partir de la fin de la configuration.")
    val profileTitle = t("بياناتك", "Your details", "Vos informations")
    val profileIntro = t("اسمك بيظهر في كل تقرير عشان المستلم يعرف إن المكالمة كانت ليك.", "Your name appears in every report so the receiver knows the call was for you.", "Votre nom apparaît dans chaque rapport pour que le destinataire sache que l'appel vous était destiné.")
    val xiaomiTitle = t("إعدادات شاومي (لازم)", "Xiaomi settings (required)", "Réglages Xiaomi (obligatoire)")
    val xiaomiIntro = t(
        "شاومي بتقفل التطبيقات في الخلفية. من غير الخطوتين دول التطبيق ممكن يقف ومتوصلكش تقارير. اضغط الزرارين وفعّل الاتنين.",
        "Xiaomi closes background apps. Without these two steps the app can stop and reports may not arrive. Tap both buttons and turn both on.",
        "Xiaomi ferme les applications en arrière-plan. Sans ces deux étapes, l'application peut s'arrêter et les rapports risquent de ne pas arriver. Appuyez sur les deux boutons et activez-les.")
    val autostartBtn = t("1. التشغيل التلقائي (Autostart)", "1. Autostart", "1. Démarrage automatique")
    val batteryBtn = t("2. البطارية: بدون قيود", "2. Battery: no restrictions", "2. Batterie : sans restrictions")
    val batteryHow = t("اختار \"بدون قيود\" (No restrictions).", "Choose \"No restrictions\".", "Choisissez « Sans restrictions ».")
    val doneMark = t("تمام", "Done", "Fait")
    val xiaomiFirst = t("اضغط الزرارين الأول.", "Tap both buttons first.", "Appuyez d'abord sur les deux boutons.")
    val recipientsStepTitle = t("الأرقام والشريحة", "Recipients and SIM", "Numéros et SIM")
    val finishTitle = t("جاهز", "All set", "Tout est prêt")
    val finishLine1 = t("المكالمات الفائتة الجديدة من دلوقتي بس هي اللي هتتبلغ.", "Only new missed calls from now on will be reported.", "Seuls les nouveaux appels manqués à partir de maintenant seront signalés.")
    fun finishTest(numbers: String) = t("هنبعت رسالة تجربة دلوقتي لـ: $numbers", "We will now send a test SMS to: $numbers", "Nous allons envoyer un SMS de test à : $numbers")
    val finishBtn = t("إنهاء وتشغيل المراقبة", "Finish and turn monitoring on", "Terminer et activer la surveillance")

    // ---------- recipients ----------
    val recipientsLabel = t("الأرقام اللي هتستلم التقرير", "Numbers that will receive the report", "Numéros qui recevront le rapport")
    val importantLabel = t("الأرقام المهمة", "Important numbers", "Numéros importants")
    val addAnother = t("+ رقم تاني", "+ Add another number", "+ Ajouter un numéro")
    val contactsIcon = t("جهات الاتصال", "Contacts", "Contacts")
    fun numberHint(i: Int, first: Boolean) = t("رقم $i", "Number $i", "Numéro $i") + " (" + (if (first) required else optional) + ")"
    fun importantHint(i: Int) = t("رقم مهم $i", "Important number $i", "Numéro important $i")
    val errEmpty = t("اكتب رقم واحد على الأقل.", "Enter at least one number.", "Saisissez au moins un numéro.")
    val errInvalid = t("الرقم غير صالح.", "This number is not valid.", "Ce numéro n'est pas valide.")
    val errDuplicate = t("الرقم ده مكرر.", "This number is entered twice.", "Ce numéro est saisi deux fois.")
    val simLabel = t("إرسال الرسائل من:", "Send SMS from:", "Envoyer les SMS depuis :")
    val simDefault = t("الشريحة الافتراضية للنظام", "System default", "SIM par défaut du système")
    fun simName(slot: Int, carrier: String) = "SIM $slot" + if (carrier.isNotBlank()) " ($carrier)" else ""
    fun simLine(name: String) = t("الشريحة: $name", "SIM: $name", "SIM : $name")
    val simDefaultShort = t("الشريحة الافتراضية", "System default SIM", "SIM par défaut")
    val contactsNeedPermission = t("لازم إذن جهات الاتصال عشان تختار رقم.", "Contacts permission is needed to pick a number.", "L'autorisation Contacts est nécessaire pour choisir un numéro.")
    val contactReadFail = t("مقدرتش أقرأ الرقم من جهة الاتصال، اكتبه يدوي.", "Couldn't read a number from that contact, type it in.", "Impossible de lire un numéro dans ce contact, saisissez-le.")
    val contactsLoading = t("بجيب جهات الاتصال...", "Loading contacts...", "Chargement des contacts...")
    val contactsNone = t("مفيش جهات اتصال بأرقام على الجهاز، اكتب الرقم يدوي.", "No contacts with numbers on this phone, type the number in.", "Aucun contact avec un numéro sur ce téléphone, saisissez le numéro.")
    val contactsSearch = t("دوّر بالاسم أو الرقم", "Search name or number", "Rechercher un nom ou un numéro")
    val contactsPickTitle = t("اختار رقم من جهات الاتصال", "Pick a number from contacts", "Choisir un numéro dans les contacts")

    // ---------- dashboard ----------
    val testBtn = t("إرسال تقرير تجريبي", "Send test report", "Envoyer un rapport test")
    val testSending = t("جاري الإرسال...", "Sending...", "Envoi...")
    val smsNotGranted = t("إذن الـ SMS غير ممنوح.", "SMS permission not granted.", "Autorisation SMS non accordée.")
    val noRecipients = t("مفيش أرقام مستلمين.", "No recipients set.", "Aucun destinataire défini.")
    val testPrefix = t("تجربة: ", "TEST: ", "TEST : ")
    val testCaller = t("متصل تجريبي", "Test caller", "Appelant test")
    val recentReports = t("آخر التقارير", "Recent reports", "Rapports récents")
    val noReports = t("لسه مفيش تقارير.", "No reports yet.", "Aucun rapport pour l'instant.")
    val showMore = t("عرض المزيد", "Show more", "Afficher plus")
    val today = t("النهاردة", "Today", "Aujourd'hui")
    val yesterday = t("امبارح", "Yesterday", "Hier")
    val testTag = t("تجربة", "Test", "Test")
    fun summaryLine(sent: Int, cap: Int?, hours: String): String =
        (if (cap != null) t("رسايل النهاردة: $sent من $cap", "SMS today: $sent of $cap", "SMS aujourd'hui : $sent sur $cap")
        else t("رسايل النهاردة: $sent", "SMS today: $sent", "SMS aujourd'hui : $sent")) + "  ·  " + hours
    val hoursAllDay = t("طول اليوم", "All day", "Toute la journée")
    val limitReached = t("وصلت الحد اليومي", "Daily limit reached", "Limite quotidienne atteinte")

    // ---------- history ----------
    val retry = t("إعادة المحاولة", "Retry", "Réessayer")
    val deliverySent = t("تم الإرسال", "Sent", "Envoyé")
    val deliveryFailed = t("فشل", "Failed", "Échec")
    val deliverySkipped = t("اتخطّت", "Skipped", "Ignoré")
    val deliveryPending = t("جاري الإرسال...", "Sending...", "Envoi...")
    val failSecurity = t("الإذن مش ممنوح للتطبيق", "Permission is not granted to the app", "L'autorisation n'est pas accordée à l'application")
    fun failUnknownCode(code: String) = t("خطأ غير معروف في الإرسال (كود $code)", "error $code", "erreur $code")
    fun failTechnical(raw: String) = t("خطأ تقني: $raw", raw, "erreur technique : $raw")
    val failGeneric = t("فشل الإرسال من الشريحة", "generic failure", "échec générique")
    val failRadioOff = t("الشبكة مقفولة أو وضع الطيران شغال", "radio off / airplane mode", "radio désactivée / mode avion")
    val failNullPdu = t("الرسالة غير صالحة", "invalid message", "message invalide")
    val failNoService = t("مفيش شبكة", "no network service", "aucun réseau")
    val failLimit = t("الشريحة وصلت حد الرسايل", "SMS limit exceeded", "limite de SMS dépassée")
    fun simMissingNote(slot: Int) = t("الشريحة $slot مش موجودة، اتبعت من الشريحة الافتراضية", "SIM $slot not found, default SIM used", "SIM $slot introuvable, SIM par défaut utilisée")
    val skipOutside = t("خارج ساعات العمل، مفيش رسالة", "outside active hours, no SMS", "hors des heures actives, aucun SMS")
    val skipMerged = t("اتجمعت مع رسالة المكالمة السابقة من نفس الرقم", "merged with the previous report from this number", "regroupé avec le rapport précédent de ce numéro")
    val skipCap = t("وصلت الحد اليومي للرسائل، مفيش رسالة", "daily SMS limit reached, no SMS", "limite quotidienne de SMS atteinte, aucun SMS")

    /** Turns a stored reason (written in any of the three languages, or a raw error) into the current language. */
    fun reason(raw: String): String {
        if (raw.isEmpty()) return ""
        for (get in KNOWN) if (raw == get(AR) || raw == get(EN) || raw == get(FRENCH)) return get(this)
        Regex("^SIM (\\d) not found, default SIM used$").find(raw)?.let { return simMissingNote(it.groupValues[1].toInt()) }
        Regex("^error (-?\\d+)$").find(raw)?.let { return failUnknownCode(it.groupValues[1]) }
        if (raw.startsWith("SecurityException")) return failSecurity
        return failTechnical(raw)
    }

    // ---------- Android-side texts (SMS body parts, notification) ----------
    val unknownNumber = t("رقم غير معروف", "Unknown number", "Numéro inconnu")
    fun calledTimes(n: Int) = t(" (اتصل $n مرات)", " (called $n times)", " (appelé $n fois)")
    val importantTag = t("[مهم] ", "[IMPORTANT] ", "[IMPORTANT] ")
    val systemWarningCaller = t("تحذير النظام", "System warning", "Alerte système")
    fun warningPrefix(who: String) = t("تحذير Missed Call Alert ($who): ", "Missed Call Alert warning ($who): ", "Alerte Missed Call Alert ($who) : ")
    fun warnPermOff(names: List<String>) =
        t("تم إيقاف إذن (" + names.joinToString("، ") + ") فالمكالمات الفائتة ممكن متتبلغش",
            "permission turned off (" + names.joinToString(", ") + "), missed calls may NOT be reported",
            "autorisation désactivée (" + names.joinToString(", ") + "), les appels manqués risquent de NE PAS être signalés")
    fun warnGap(hours: Long) = t("المراقبة كانت واقفة حوالي $hours ساعة", "monitoring was not running for about $hours h", "la surveillance n'a pas tourné pendant environ $hours h")
    val warnJoin = t("، ", "; ", "; ")
    val notifChannel = t("المراقبة", "Monitoring", "Surveillance")
    val notifTitle = t("Missed Call Alert يعمل", "Missed Call Alert is running", "Missed Call Alert fonctionne")
    val notifText = t("المكالمات الفائتة الجديدة بتتبلغ بالـ SMS", "New missed calls are reported by SMS", "Les nouveaux appels manqués sont signalés par SMS")

    // ---------- settings ----------
    val languageTitle = t("اللغة", "Language", "Langue")
    val themeTitle = t("المظهر", "Appearance", "Apparence")
    val themeSystem = t("النظام", "System", "Système")
    val themeLight = t("فاتح", "Light", "Clair")
    val themeDark = t("غامق", "Dark", "Sombre")

    // ---------- mode (missed calls or incoming SMS) ----------
    val modeTitle = t("وضع التطبيق", "App mode", "Mode de l'application")
    val modeCalls = t("مكالمات فايتة", "Missed calls", "Appels manqués")
    val modeSms = t("رسايل واردة", "Incoming SMS", "SMS entrants")
    val modeCallsHint = t("التطبيق بيبعت SMS بتفاصيل المكالمة اللي فاتتك.", "The app sends an SMS with the details of a call you missed.", "L'application envoie un SMS avec les détails d'un appel manqué.")
    val modeSmsHint = t(
        "التطبيق بيحوّل كل رسالة واردة للأرقام اللي تحت، أي مرسل وأي وقت، والحد اليومي بس هو اللي بيوقف الإرسال.",
        "The app forwards every incoming SMS to the numbers below, from any sender at any hour; only the daily limit stops it.",
        "L'application transfère chaque SMS entrant aux numéros ci-dessous, de n'importe quel expéditeur à toute heure ; seule la limite quotidienne l'arrête.")
    fun modeLine(name: String) = t("الوضع: $name", "Mode: $name", "Mode : $name")
    val smsTemplateHint = t(
        "اكتب {text} مكان نص الرسالة الواردة.",
        "Put {text} where the incoming message goes.",
        "Mettez {text} à la place du message reçu.")
    val previewSmsText = t("كود التحقق 1234", "Your code is 1234", "Votre code est 1234")
    val testSmsBody = t("رسالة تجربة", "Test message", "Message de test")
    fun smsFrom(who: String) = t("رسالة من $who", "SMS from $who", "SMS de $who")
    val statusSmsOn = t("شغال، بيحوّل الرسايل الواردة", "Working, forwarding incoming SMS", "En marche, transfert des SMS entrants")
    val statusSmsDetail = t(
        "أي رسالة واردة بتتبعت على طول للأرقام اللي تحت.",
        "Every incoming SMS is sent right away to the numbers below.",
        "Chaque SMS entrant est envoyé tout de suite aux numéros ci-dessous.")
    val ownerHint = t("الاسم", "Name", "Nom")
    val phoneHint = t("رقمك (اختياري)", "Your phone number (optional)", "Votre numéro (facultatif)")
    val companyLabel = t("الشركة", "Company", "Entreprise")
    val companyOtherOption = t("شركة تانية", "Another company", "Autre entreprise")
    val companyOtherHint = t("اكتب اسم الشركة", "Type the company name", "Saisissez le nom de l'entreprise")
    val companyPick = t("اختار الشركة", "Choose a company", "Choisir l'entreprise")
    val errName = t("اكتب الاسم.", "Enter your name.", "Saisissez votre nom.")
    val errCompany = t("اختار الشركة أو اكتب اسمها.", "Choose a company or type its name.", "Choisissez une entreprise ou saisissez son nom.")
    val errPhone = t("رقمك غير صالح.", "Your number is not valid.", "Votre numéro n'est pas valide.")
    val templateTitle = t("نص الرسالة", "Message template", "Modèle de message")
    val templateError = t("نص الرسالة فاضي.", "Template is empty.", "Le modèle est vide.")
    fun preview(text: String) = t("معاينة: ", "Preview: ", "Aperçu : ") + text
    val previewTooLong = t("تحذير: الرسالة أطول من SMS واحدة وهتتحاسب أكتر.", "Warning: longer than one SMS, it costs more.", "Attention : plus d'un SMS, cela coûte plus cher.")
    val previewName = t("أحمد", "Ahmed", "Ahmed")
    val sendingOptions = t("خيارات الإرسال", "Sending options", "Options d'envoi")
    val activeSwitch = t("ابعت في ساعات العمل بس", "Send only during working hours", "Envoyer seulement pendant les heures de travail")
    val activeHint = t("بره الوقت ده مفيش رسايل بتتبعت (المكالمات اللي بره الوقت مش بتتبلغ بعدين).", "Outside this time no SMS is sent (calls outside it are not reported later).", "En dehors de ces heures aucun SMS n'est envoyé (les appels hors de cette plage ne sont pas signalés plus tard).")
    val from = t("من", "From", "De")
    val to = t("إلى", "to", "à")
    val mergeSwitch = t("اجمع المكالمات المتكررة", "Merge repeated calls", "Regrouper les appels répétés")
    val mergeHint = t("لو نفس الرقم رن أكتر من مرة خلال 5 دقايق، بتتبعت رسالة واحدة بس.", "If the same number calls several times within 5 minutes, only one SMS is sent.", "Si le même numéro appelle plusieurs fois en 5 minutes, un seul SMS est envoyé.")
    val capSwitch = t("حد أقصى للرسايل في اليوم", "Daily SMS limit", "Limite quotidienne de SMS")
    val capHint = t("لما العدد يخلص التطبيق بيبطل يبعت لحد بكرة. كل رقم مستلم بيتحسب رسالة.", "When it is used up the app stops sending until tomorrow. Each recipient counts as one SMS.", "Une fois la limite atteinte, l'application arrête d'envoyer jusqu'au lendemain. Chaque destinataire compte comme un SMS.")
    val capCountHint = t("عدد الرسايل", "Number of SMS", "Nombre de SMS")
    val errCap = t("الحد اليومي لازم يكون رقم من 1 لـ 1000.", "Daily limit must be a number from 1 to 1000.", "La limite quotidienne doit être un nombre de 1 à 1000.")
    val importantHelp = t(
        "مكالمة من الأرقام دي بتتبعت فورًا وعليها كلمة [مهم] ومش بتتجمع ولا بتتوقف بالحد اليومي.",
        "Calls from these numbers are sent right away marked [IMPORTANT], never merged, and not stopped by the daily limit.",
        "Les appels de ces numéros sont envoyés immédiatement, marqués [IMPORTANT], jamais regroupés et non bloqués par la limite quotidienne.")
    val discardTitle = t("تجاهل التغييرات؟", "Discard changes?", "Abandonner les modifications ?")
    val discardText = t("فيه تعديلات لسه متحفظتش.", "You have changes that are not saved.", "Vous avez des modifications non enregistrées.")
    val discard = t("تجاهل", "Discard", "Abandonner")
    val keepEditing = t("كمّل تعديل", "Keep editing", "Continuer")

    // ---------- diagnostics ----------
    val diagTitle = t("تشخيص المراقبة", "Detection diagnostics", "Diagnostic de la surveillance")
    val diagMode = t("الوضع: ", "Mode: ", "Mode : ")
    val diagLastSms = t("آخر رسالة اتحوّلت: ", "Last SMS forwarded: ", "Dernier SMS transféré : ")
    val on = t("شغالة", "ON", "ACTIF")
    val off = t("متوقفة", "OFF", "INACTIF")
    val none = t("مفيش", "none", "aucun")
    val diagMonitoring = t("المراقبة: ", "Monitoring: ", "Surveillance : ")
    val diagMissing = t("أذونات ناقصة: ", "Missing permissions: ", "Autorisations manquantes : ")
    val diagLastCheck = t("آخر فحص: ", "Last check: ", "Dernier contrôle : ")
    val diagNever = t("لسه", "not yet", "pas encore")
    val diagChecks = t("عدد الفحوصات: ", "Checks run: ", "Contrôles effectués : ")
    val diagRows = t("صفوف سجل المكالمات المقروءة: ", "Call-log rows read: ", "Lignes du journal lues : ")
    val diagNewest = t("أحدث مكالمة في السجل: ", "Newest call-log row: ", "Dernière ligne du journal : ")
    val diagFound = t("مكالمات فائتة جديدة في آخر فحص: ", "New missed calls in last check: ", "Nouveaux appels manqués au dernier contrôle : ")
    val diagNoteLabel = t("ملاحظة: ", "Note: ", "Note : ")
    val diagWatching = t("بيراقب المكالمات الفائتة بعد: ", "Watching missed calls after: ", "Surveille les appels manqués après : ")
    val diagWarning = t("آخر تحذير اتبعت للمستلمين: ", "Last warning sent to recipients: ", "Dernière alerte envoyée aux destinataires : ")
    val checkNow = t("افحص الآن", "Check now", "Vérifier maintenant")
    val checking = t("جاري الفحص...", "Checking...", "Vérification...")
    val autostartOpen = t("التشغيل التلقائي (شاومي)", "Autostart settings (Xiaomi)", "Démarrage automatique (Xiaomi)")
    val batteryOpen = t("البطارية: بدون قيود", "Battery: no restrictions", "Batterie : sans restrictions")
    val autostartManual = t("افتحها من: الإعدادات > التطبيقات > إدارة التطبيقات > Missed Call Alert > التشغيل التلقائي", "Open: Settings > Apps > Manage apps > Missed Call Alert > Autostart", "Ouvrir : Paramètres > Applications > Gérer les applications > Missed Call Alert > Démarrage automatique")
    val batteryManual = t("الاستثناء مفعّل بالفعل. في شاومي اختار \"بدون قيود\" من معلومات التطبيق > توفير البطارية.", "Already allowed. On Xiaomi also set \"No restrictions\" in App info > Battery saver.", "Déjà autorisé. Sur Xiaomi, choisissez aussi « Sans restrictions » dans Infos de l'app > Économiseur de batterie.")

    /** Diagnostics notes written by the detector in English, shown in the current language. */
    fun diagNote(raw: String): String = when {
        raw.isEmpty() -> ""
        raw == "monitoring is OFF" -> t("المراقبة متوقفة", raw, "la surveillance est désactivée")
        raw == "no baseline" -> t("لسه مفيش نقطة بداية", raw, "aucun point de départ")
        raw.endsWith(" not granted") -> t("الإذن ناقص: ", "Permission missing: ", "Autorisation manquante : ") + permName(raw.removeSuffix(" not granted"))
        raw.startsWith("call log query returned null") -> t("الموبايل رفض قراءة سجل المكالمات", raw, "le téléphone a refusé de lire le journal d'appels")
        raw.startsWith("0 call-log rows visible") -> t("السجل فاضي أو الموبايل مخبيه عن التطبيق", raw, "le journal est vide ou masqué à l'application")
        raw.startsWith("SecurityException") -> t("الإذن مش ممنوح: ", "SecurityException: ", "autorisation non accordée : ") + raw.substringBefore(":") + ": " + raw.substringAfter(": ", "")
        else -> raw
    }
    fun diagSource(raw: String): String = when (raw) {
        "app-open" -> t("فتح التطبيق", raw, "ouverture de l'app")
        "tick" -> t("فحص دوري", raw, "contrôle périodique")
        "observer" -> t("تغيير في السجل", raw, "changement dans le journal")
        "call-ended" -> t("انتهاء مكالمة", raw, "fin d'appel")
        "boot" -> t("تشغيل الموبايل", raw, "démarrage du téléphone")
        "job" -> t("مهمة دورية", raw, "tâche planifiée")
        "manual" -> t("يدوي", raw, "manuel")
        else -> raw
    }

    companion object {
        const val AR_CODE = "ar"
        const val EN_CODE = "en"
        const val FR_CODE = "fr"

        /** Every language the app offers, in the order they are shown in Settings. */
        val LANGS = listOf(AR_CODE, EN_CODE, FR_CODE)
        /** Language names are written in their own language, so they never need translating. */
        val LANG_NAMES = listOf("العربية", "English", "Français")

        val AR by lazy { Strings(AR_CODE) }
        val EN by lazy { Strings(EN_CODE) }
        val FRENCH by lazy { Strings(FR_CODE) }

        private val KNOWN: List<(Strings) -> String> = listOf(
            { it.failGeneric }, { it.failRadioOff }, { it.failNullPdu }, { it.failNoService }, { it.failLimit },
            { it.skipOutside }, { it.skipMerged }, { it.skipCap }
        )
    }
}
