package com.missedcall.reporter

/** The owner's profile. Name and company appear in every SMS; the phone number is optional. */
data class Profile(val name: String, val phone: String, val company: String)

/** Where a saved profile can additionally be sent. Today nothing is sent anywhere: see [LocalOnlySink]. */
interface ProfileSink { fun onSaved(profile: Profile) }

/** Default sink: the profile stays on this phone. Replace it to add a backend later, no other code changes. */
object LocalOnlySink : ProfileSink { override fun onSaved(profile: Profile) { } }

/** Reads and writes the profile. All screens go through this class. */
class ProfileRepository(private val store: Store, private val sink: ProfileSink = LocalOnlySink) {
    fun load() = Profile(store.owner, store.phone, store.company)
    fun save(p: Profile) {
        store.owner = p.name.trim(); store.phone = p.phone.trim(); store.company = p.company.trim()
        sink.onSaved(load())
    }
}

/** The company dropdown. To change the list edit [TOP] only. The last dropdown entry (other) is added by the UI. */
object Companies {
    // Verified list, in order. Edit only this to change the dropdown.
    val TOP: List<String> = listOf(
        "Teleperformance Egypt", "Concentrix Egypt", "Xceed", "VOIS Egypt", "Sutherland Egypt",
        "RAYA CX", "iSON Xperiences", "Foundever Egypt", "ETISAL International", "Intelcia Egypt"
    )
    fun isListed(company: String) = TOP.contains(company)
}
