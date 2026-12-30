package top.maary.basketmanager.re.domain.model

enum class OfferStatus(val code: String) {
    PENDING("PENDING"),
    ACCEPTED("ACCEPTED"),
    REJECTED("REJECTED"),
    WITHDRAWN("WITHDRAWN");

    companion object {
        fun fromCode(code: String?): OfferStatus {
            return entries.find { it.code.equals(code, ignoreCase = true) } ?: PENDING
        }
    }
}

data class PendingOffer(
    val id: Long = 0,
    val gameId: Long,
    val playerId: Long,
    val teamId: Long,
    val salary: Int,
    val years: Int,
    val isRenewal: Boolean,
    val createdMatchday: Int,
    val resolveMatchday: Int,
    val status: OfferStatus = OfferStatus.PENDING
)

data class OfferSubmissionResult(
    val success: Boolean,
    val offer: PendingOffer? = null,
    val message: String
)
