package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityLog
import com.example.data.MemberRole
import com.example.data.Studio
import com.example.data.StudioMember
import com.example.data.StudioRepository
import com.example.data.UserProfile
import com.example.i18n.AppLanguage
import com.example.i18n.LocalePreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionData(
    val profile: UserProfile?,
    val studios: List<Studio>,
    val activeStudio: Studio?
)

class SessionViewModel(
    private val repository: StudioRepository,
    private val localePreferences: LocalePreferences,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String?,
    private val userPhotoUrl: String?
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val preferredLanguage: StateFlow<AppLanguage> = localePreferences.languageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppLanguage.EN
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = userPhotoUrl,
                preferredLanguage = preferredLanguage.value.code
            )
        }
    }

    val sessionState: StateFlow<UiState<SessionData>> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeMyStudios(currentUserId)
    ) { profile, studios ->
        val active = studios.firstOrNull { it.id == profile?.activeStudioId } ?: studios.firstOrNull()
        SessionData(profile = profile, studios = studios, activeStudio = active)
    }
        .toUiState("SessionVM", "Failed to load studio session")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val membersState: StateFlow<UiState<List<StudioMember>>> = sessionState
        .flatMapLatest { state ->
            val studioId = (state as? UiState.Success)?.data?.activeStudio?.id
            if (studioId.isNullOrBlank()) {
                flowOf<UiState<List<StudioMember>>>(UiState.Success(emptyList()))
            } else {
                repository.observeStudioMembers(studioId, currentUserId)
                    .toUiState("SessionVM", "Failed to load studio members")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> = sessionState
        .flatMapLatest { state ->
            val studioId = (state as? UiState.Success)?.data?.activeStudio?.id
            if (studioId.isNullOrBlank()) {
                flowOf<UiState<List<ActivityLog>>>(UiState.Success(emptyList()))
            } else {
                repository.observeActivityLogs(studioId, currentUserId)
                    .toUiState("SessionVM", "Failed to load activity logs")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun clearFeedback() {
        _feedback.value = null
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            localePreferences.setLanguage(language)
            repository.updatePreferredLanguage(language.code)
        }
    }

    fun createStudio(
        studioName: String,
        ownerName: String,
        specialty: String,
        address: String,
        phone: String,
        studioEmail: String,
        currency: String,
        timezone: String,
        language: AppLanguage,
        depositPercent: Long
    ) {
        viewModelScope.launch {
            _busy.value = true
            localePreferences.setLanguage(language)
            val result = repository.createStudioOnboarding(
                studioName = studioName,
                ownerDisplayName = ownerName,
                ownerEmail = userEmail,
                artistSpecialty = specialty,
                address = address,
                phone = phone,
                studioEmail = studioEmail,
                currency = currency,
                timezone = timezone,
                defaultLanguage = language.code,
                defaultDepositPercent = depositPercent
            )
            _busy.value = false
            result.onFailure { _feedback.value = it.localizedMessage ?: "Failed to create studio" }
        }
    }

    fun switchStudio(studioId: String) {
        viewModelScope.launch {
            repository.setActiveStudio(studioId)
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to switch studio" }
        }
    }

    fun updateStudioSettings(
        studio: Studio,
        name: String,
        address: String,
        phone: String,
        email: String,
        currency: String,
        timezone: String,
        language: AppLanguage,
        depositPercent: Long,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            localePreferences.setLanguage(language)
            val result = repository.updateStudio(
                studio = studio,
                name = name,
                address = address,
                phone = phone,
                email = email,
                currency = currency,
                timezone = timezone,
                defaultLanguage = language.code,
                defaultDepositPercent = depositPercent
            )
            _busy.value = false
            result
                .onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update studio" }
        }
    }

    fun addTeamMember(
        studio: Studio,
        memberUid: String,
        displayName: String,
        email: String,
        role: MemberRole,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.addStudioMember(
                studio = studio,
                memberUid = memberUid,
                displayName = displayName,
                email = email,
                role = role
            )
            _busy.value = false
            result
                .onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to add team member" }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

internal fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(tag, fallbackError, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
        }
