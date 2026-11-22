package com.example.containment.ui.screens

/** Banner presentation state; runtime read/unlock authority comes from the saved run. */
data class FirstMessageUiState(
    val arrivedAtMillis: Long? = null,
    val bannerDismissed: Boolean = false,
    val isRead: Boolean = false
) {
    val showBanner: Boolean get() = arrivedAtMillis != null && !bannerDismissed
    val hasUnreadMessage: Boolean get() = arrivedAtMillis != null && !isRead

    fun arrive(nowMillis: Long): FirstMessageUiState =
        if (arrivedAtMillis == null) copy(arrivedAtMillis = nowMillis) else this

    fun dismissBanner(): FirstMessageUiState = copy(bannerDismissed = true)

    fun read(): FirstMessageUiState =
        if (arrivedAtMillis == null) this else copy(isRead = true, bannerDismissed = true)
}
