package com.tapbook.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.tapbook.app.data.local.entity.AccountType
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.DeviceRole
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.AppLanguage
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.components.ChannelPicker
import com.tapbook.app.ui.components.ModeSwitcher
import com.tapbook.app.ui.settings.CountryPicker

@Composable
fun OnboardingScreen(
    copy: UiCopy,
    step: Int,
    settings: AppSettingsEntity,
    role: DeviceRole,
    notifyGranted: Boolean,
    joinCodeInput: String,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onMode: (AppMode) -> Unit,
    onCountry: (AppCountry) -> Unit,
    onLanguage: (String) -> Unit,
    onToggleChannel: (String, Boolean) -> Unit,
    onRole: (DeviceRole) -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoin: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestSms: () -> Unit = {},
    accountType: AccountType? = null,
    onAccountType: (AccountType) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val staff = role == DeviceRole.STAFF
    val lastStep = (staff && step >= 2) || step >= 5
    val canAdvance = staff || step != 1 || accountType != null
    val focus = LocalFocusManager.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(copy.appName, style = MaterialTheme.typography.headlineSmall)
            when (step) {
                0 -> {
                    Text(copy.welcomeTitle, style = MaterialTheme.typography.titleMedium)
                    Text(copy.welcomeBody)
                }
                1 -> {
                    Text(copy.chooseRole, style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = { onRole(DeviceRole.OWNER) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(copy.ownerRole)
                    }
                    OutlinedButton(
                        onClick = { onRole(DeviceRole.STAFF) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(copy.staffRole)
                    }
                    Text(if (staff) copy.staffRoleBody else copy.ownerRoleBody)
                    if (!staff) {
                        AccountTypePicker(
                            labels = AccountTypeLabels.forLanguage(settings.languageCode),
                            selected = accountType,
                            onSelect = onAccountType
                        )
                    }
                }
                2 -> {
                    if (staff) {
                        Text(copy.joinCode, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = onJoinCodeChange,
                            placeholder = { Text(copy.joinCodeHint) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focus.clearFocus()
                                    onJoin()
                                }
                            )
                        )
                        Button(
                            onClick = {
                                focus.clearFocus()
                                onJoin()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) { Text(copy.join) }
                        LanguageChips(copy, settings.languageCode, onLanguage)
                    } else {
                        Text(copy.chooseMode, style = MaterialTheme.typography.titleMedium)
                        ModeSwitcher(mode = settings.mode, copy = copy, onChange = onMode, modifier = Modifier.fillMaxWidth())
                    }
                }
                3 -> {
                    LanguageChips(copy, settings.languageCode, onLanguage)
                    if (!staff) CountryPicker(copy, settings.countryCode, onCountry)
                }
                4 -> {
                    if (staff) {
                        Text(if (notifyGranted) copy.smsOn else copy.smsOff)
                    } else {
                        ChannelPicker(
                            copy = copy,
                            countryCode = settings.countryCode,
                            selectedIds = settings.trackedIds(),
                            onToggle = onToggleChannel
                        )
                    }
                }
                else -> {
                    Text(copy.smsPermissionTitle, style = MaterialTheme.typography.titleMedium)
                    Text(copy.smsPermissionBody)
                    Button(
                        onClick = onRequestSms,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(copy.grantSms)
                    }
                    if (!notifyGranted) {
                        Button(
                            onClick = onOpenNotificationAccess,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(copy.grantPermission)
                        }
                    } else {
                        Text(copy.smsOn, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (step > 0) {
            OutlinedButton(
                onClick = {
                    focus.clearFocus()
                    onBack()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) { Text(copy.back) }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                focus.clearFocus()
                if (lastStep) onFinish() else onNext()
            },
            enabled = canAdvance,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(
                when {
                    staff && step >= 2 -> copy.next
                    lastStep -> copy.continueLabel
                    else -> copy.next
                }
            )
        }
    }
}

@Composable
private fun LanguageChips(
    copy: UiCopy,
    selectedCode: String,
    onLanguage: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.language, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.all.forEach { language ->
                FilterChip(
                    selected = selectedCode == language.code,
                    onClick = { onLanguage(language.code) },
                    label = { Text(language.displayName) }
                )
            }
        }
    }
}
