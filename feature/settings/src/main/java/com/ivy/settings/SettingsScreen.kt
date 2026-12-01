package com.ivy.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.design.l1_buildingBlocks.IconScale
import com.ivy.design.l1_buildingBlocks.IvyIconScaled
import com.ivy.design.utils.thenIf
import com.ivy.legacy.Constants
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.rootScreen
import com.ivy.navigation.AttributionsScreen
import com.ivy.navigation.ContributorsScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.FeaturesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.ReleasesScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.haptics.hapticOnValue
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.RockerSwitch
import com.ivy.ui.neo.components.SplitFlapCounter
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.modal.ChooseStartDateOfMonthModal
import com.ivy.wallet.ui.theme.modal.CurrencyModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.NameModal
import com.ivy.wallet.ui.theme.modal.ProgressModal
import java.util.Locale

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.SettingsScreen() {
    val viewModel: SettingsViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()
    val rootScreen = rootScreen()

    UI(
        currencyCode = uiState.currencyCode,
        theme = uiState.currentTheme,
        onSwitchTheme = {
            viewModel.onEvent(SettingsEvent.SwitchTheme)
        },
        lockApp = uiState.lockApp,
        showNotifications = uiState.showNotifications,
        hideCurrentBalance = uiState.hideCurrentBalance,
        hideIncome = uiState.hideIncome,
        hapticsEnabled = uiState.hapticsEnabled,
        privacyHideOnLaunch = uiState.privacyHideOnLaunch,
        progressState = uiState.progressState,
        treatTransfersAsIncomeExpense = uiState.treatTransfersAsIncomeExpense,
        nameLocalAccount = uiState.name,
        startDateOfMonth = uiState.startDateOfMonth.toInt(),
        languageOptionVisible = uiState.languageOptionVisible,
        onSetCurrency = {
            viewModel.onEvent(SettingsEvent.SetCurrency(it))
        },
        onSetName = {
            viewModel.onEvent(SettingsEvent.SetName(it))
        },
        onBackupData = {
            viewModel.onEvent(SettingsEvent.BackupData(rootScreen))
        },
        onExportToCSV = {
            viewModel.onEvent(SettingsEvent.ExportToCsv(rootScreen))
        },
        onSetLockApp = {
            viewModel.onEvent(SettingsEvent.SetLockApp(it))
        },
        onSetShowNotifications = {
            viewModel.onEvent(SettingsEvent.SetShowNotifications(it))
        },
        onSetHideCurrentBalance = {
            viewModel.onEvent(SettingsEvent.SetHideCurrentBalance(it))
        },
        onSetHideIncome = {
            viewModel.onEvent(SettingsEvent.SetHideIncome(it))
        },
        onSetHaptics = {
            viewModel.onEvent(SettingsEvent.SetHapticsEnabled(it))
        },
        onSetPrivacyHideOnLaunch = {
            viewModel.onEvent(SettingsEvent.SetPrivacyHideOnLaunch(it))
        },
        onSetStartDateOfMonth = {
            viewModel.onEvent(SettingsEvent.SetStartDateOfMonth(it))
        },
        onSetTreatTransfersAsIncExp = {
            viewModel.onEvent(SettingsEvent.SetTransfersAsIncomeExpense(it))
        },
        onDeleteAllUserData = {
            viewModel.onEvent(SettingsEvent.DeleteAllUserData)
        },
        onDeleteCloudUserData = {
            viewModel.onEvent(SettingsEvent.DeleteCloudUserData)
        },
        onSwitchLanguage = {
            viewModel.onEvent(SettingsEvent.SwitchLanguage)
        }
    )
}

@ExperimentalFoundationApi
@Composable
@Suppress("LongMethod")
private fun BoxWithConstraintsScope.UI(
    currencyCode: String,
    theme: Theme,
    onSwitchTheme: () -> Unit,
    lockApp: Boolean,
    nameLocalAccount: String?,
    languageOptionVisible: Boolean,
    onSetCurrency: (String) -> Unit,
    startDateOfMonth: Int = 1,
    showNotifications: Boolean = true,
    hideCurrentBalance: Boolean = false,
    hideIncome: Boolean = false,
    hapticsEnabled: Boolean = true,
    privacyHideOnLaunch: Boolean = false,
    progressState: Boolean = false,
    treatTransfersAsIncomeExpense: Boolean = false,
    onSetName: (String) -> Unit = {},
    onBackupData: () -> Unit = {},
    onExportToCSV: () -> Unit = {},
    onSetLockApp: (Boolean) -> Unit = {},
    onSetShowNotifications: (Boolean) -> Unit = {},
    onSetTreatTransfersAsIncExp: (Boolean) -> Unit = {},
    onSetHideCurrentBalance: (Boolean) -> Unit = {},
    onSetHideIncome: (Boolean) -> Unit = {},
    onSetHaptics: (Boolean) -> Unit = {},
    onSetPrivacyHideOnLaunch: (Boolean) -> Unit = {},
    onSetStartDateOfMonth: (Int) -> Unit = {},
    onDeleteAllUserData: () -> Unit = {},
    onDeleteCloudUserData: () -> Unit = {},
    onSwitchLanguage: () -> Unit = {}
) {
    var currencyModalVisible by remember { mutableStateOf(false) }
    var nameModalVisible by remember { mutableStateOf(false) }
    var chooseStartDateOfMonthVisible by remember { mutableStateOf(false) }
    var deleteCloudDataModalVisible by remember { mutableStateOf(false) }
    var deleteAllDataModalVisible by remember { mutableStateOf(false) }
    var deleteAllDataModalFinalVisible by remember { mutableStateOf(false) }
    val nav = navigation()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .background(Neo.colors.canvas)
            .testTag("settings_lazy_column")
    ) {
        item {
            val rootScreen = rootScreen()
            NeoTopBar(
                title = stringResource(R.string.settings),
                onBack = { nav.onBackPressed() },
                modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            ) {
                NeoChipButton(
                    text = "${rootScreen.buildVersionName} (${rootScreen.buildVersionCode})",
                    onClick = { nav.navigateTo(ReleasesScreen) },
                )
            }

            Spacer(Modifier.height(8.dp))

            CurrencyButton(currency = currencyCode) {
                currencyModalVisible = true
            }

            Spacer(Modifier.height(12.dp))

            AccountCard(
                nameLocalAccount = nameLocalAccount,
            ) {
                nameModalVisible = true
            }

//            Spacer(Modifier.height(20.dp))
//            Premium()
        }

        item {
            SettingsSectionDivider(text = stringResource(R.string.import_export))

            Spacer(Modifier.height(16.dp))

            val nav = navigation()
            ExportCSV {
                onExportToCSV()
            }

            Spacer(Modifier.height(12.dp))

            SettingsDefaultButton(
                icon = R.drawable.ic_vue_security_shield,
                text = stringResource(R.string.backup_data),
                iconPadding = 8.dp
            ) {
                onBackupData()
            }

            Spacer(Modifier.height(12.dp))

            SettingsPrimaryButton(
                icon = R.drawable.ic_export_csv,
                text = stringResource(R.string.import_data)
            ) {
                nav.navigateTo(
                    ImportScreen(
                        launchedFromOnboarding = false
                    )
                )
            }
        }

        item {
            SettingsSectionDivider(text = stringResource(R.string.app_settings))

            Spacer(Modifier.height(16.dp))

            AppThemeButton(
                icon = when (theme) {
                    Theme.LIGHT -> R.drawable.home_more_menu_light_mode
                    Theme.DARK -> R.drawable.home_more_menu_dark_mode
                    Theme.AMOLED_DARK -> R.drawable.home_more_menu_amoled_dark_mode
                    Theme.AUTO -> R.drawable.home_more_menu_auto_mode
                },
                label = when (theme) {
                    Theme.LIGHT -> stringResource(R.string.light_mode)
                    Theme.DARK -> stringResource(R.string.dark_mode)
                    Theme.AMOLED_DARK -> stringResource(R.string.amoled_mode)
                    Theme.AUTO -> stringResource(R.string.auto_mode)
                }
            ) {
                onSwitchTheme()
            }

            Spacer(Modifier.height(12.dp))

            val nav = navigation()
//            SettingsDefaultButton(
//                icon = R.drawable.ic_custom_atom_m,
//                text = "Features"
//            ) {
//                nav.navigateTo(FeaturesScreen)
//            }
//
//            Spacer(Modifier.height(12.dp))

            if (languageOptionVisible) {
                SettingsDefaultButton(
                    icon = R.drawable.ic_vue_location_global,
                    iconPadding = 6.dp,
                    text = stringResource(R.string.language),
                    description = Locale.getDefault().displayName
                ) {
                    onSwitchLanguage()
                }

                Spacer(Modifier.height(12.dp))
            }

            SettingsDefaultButton(
                icon = R.drawable.ic_currency,
                text = stringResource(R.string.exchange_rates),
            ) {
                nav.navigateTo(ExchangeRatesScreen)
            }

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = lockApp,
                onSetLockApp = onSetLockApp,
                text = stringResource(R.string.lock_app),
                icon = R.drawable.ic_custom_fingerprint_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = showNotifications,
                onSetLockApp = onSetShowNotifications,
                text = stringResource(R.string.show_notifications),
                icon = R.drawable.ic_notification_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = hideCurrentBalance,
                onSetLockApp = onSetHideCurrentBalance,
                text = stringResource(R.string.hide_balance),
                description = stringResource(R.string.hide_balance_description),
                icon = R.drawable.ic_hide_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = hideIncome,
                onSetLockApp = onSetHideIncome,
                text = stringResource(R.string.hide_income),
                description = stringResource(R.string.hide_income_description),
                icon = R.drawable.ic_hide_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = privacyHideOnLaunch,
                onSetLockApp = onSetPrivacyHideOnLaunch,
                text = stringResource(R.string.privacy_hide_on_launch),
                description = stringResource(R.string.privacy_hide_on_launch_description),
                icon = R.drawable.ic_hide_m
            )

            Spacer(Modifier.height(12.dp))

            val haptics = LocalAppHaptics.current
            AppSwitch(
                lockApp = hapticsEnabled,
                onSetLockApp = { enabled ->
                    onSetHaptics(enabled)
                    // The setting is stored by now, so turning it on is felt right away.
                    if (enabled) haptics.success()
                },
                text = stringResource(R.string.haptic_feedback),
                description = stringResource(R.string.haptic_feedback_description),
                icon = R.drawable.ic_haptics_m,
                haptic = null,
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = treatTransfersAsIncomeExpense,
                onSetLockApp = onSetTreatTransfersAsIncExp,
                text = stringResource(R.string.transfers_as_income_expense),
                description = stringResource(R.string.transfers_as_income_expense_description),
                icon = R.drawable.ic_custom_transfer_m
            )

            Spacer(Modifier.height(12.dp))

            StartDateOfMonth(
                startDateOfMonth = startDateOfMonth
            ) {
                chooseStartDateOfMonthVisible = true
            }

            Spacer(Modifier.height(12.dp))

            CustomFeatures(
                onClick = { nav.navigateTo(FeaturesScreen) }
            )
        }

//        item {
//            SettingsSectionDivider(text = stringResource(R.string.experimental))
//
//            Spacer(Modifier.height(16.dp))
//
//            val nav = navigation()
//            SettingsDefaultButton(
//                icon = R.drawable.ic_custom_atom_m,
//                text = stringResource(R.string.experimental_settings)
//            ) {
//                nav.navigateTo(ExperimentalScreen)
//            }
//        }

        item {
            SettingsSectionDivider(text = stringResource(R.string.other))

            Spacer(Modifier.height(16.dp))

            val rootScreen = rootScreen()
            SettingsPrimaryButton(
                icon = R.drawable.ic_custom_star_m,
                text = stringResource(R.string.rate_us_on_google_play)
            ) {
                rootScreen.reviewIvyWallet(dismissReviewCard = false)
            }

            Spacer(Modifier.height(12.dp))

            SettingsPrimaryButton(
                icon = R.drawable.ic_custom_family_m,
                text = stringResource(R.string.share_ivy_wallet)
            ) {
                rootScreen.shareIvyWallet()
            }

            Spacer(Modifier.height(12.dp))

            SettingsPrimaryButton(
                icon = R.drawable.github_logo,
                iconPadding = 10.dp,
                text = stringResource(R.string.ivy_wallet_is_opensource)
            ) {
                rootScreen.openUrlInBrowser(url = Constants.URL_IVY_WALLET_REPO)
            }
        }

        item {
            SettingsSectionDivider(text = stringResource(R.string.product))

            Spacer(Modifier.height(12.dp))

            IvyTelegram()

            Spacer(Modifier.height(16.dp))

            HelpCenter()

            Spacer(Modifier.height(12.dp))

            Releases(nav = nav)

            Spacer(Modifier.height(12.dp))

            ReportBug()

            Spacer(Modifier.height(12.dp))

            val rootActivity = rootScreen()
            RequestFeature {
                rootActivity.openUrlInBrowser(Constants.URL_GITHUB_NEW_ISSUE)
            }

            Spacer(Modifier.height(12.dp))

            ContactSupport()

            Spacer(Modifier.height(12.dp))

            Contributors(nav = nav)

            Spacer(Modifier.height(12.dp))

            Attributions()

            Spacer(Modifier.height(12.dp))

            TCAndPrivacyPolicy()
        }

        item {
            SettingsSectionDivider(
                text = stringResource(R.string.danger_zone),
                danger = true,
            )

            Spacer(Modifier.height(16.dp))

            SettingsPrimaryButton(
                icon = R.drawable.ic_delete,
                text = stringResource(R.string.delete_all_user_data),
                danger = true,
            ) {
                deleteAllDataModalVisible = true
            }
        }

        item {
            Spacer(modifier = Modifier.height(120.dp)) // last item spacer
        }
    }

    CurrencyModal(
        title = stringResource(R.string.set_currency),
        initialCurrency = IvyCurrency.fromCode(currencyCode),
        visible = currencyModalVisible,
        dismiss = { currencyModalVisible = false }
    ) {
        onSetCurrency(it)
    }

    NameModal(
        visible = nameModalVisible,
        name = nameLocalAccount ?: "",
        dismiss = { nameModalVisible = false }
    ) {
        onSetName(it)
    }

    ChooseStartDateOfMonthModal(
        visible = chooseStartDateOfMonthVisible,
        selectedStartDateOfMonth = startDateOfMonth,
        dismiss = { chooseStartDateOfMonthVisible = false }
    ) {
        onSetStartDateOfMonth(it)
    }

    DeleteModal(
        title = stringResource(R.string.delete_all_user_data_question),
        description = stringResource(
            R.string.delete_all_user_data_warning,
            stringResource(R.string.your_account)
        ),
        visible = deleteAllDataModalVisible,
        dismiss = { deleteAllDataModalVisible = false },
        onDelete = {
            deleteAllDataModalVisible = false
            deleteAllDataModalFinalVisible = true
        }
    )

    DeleteModal(
        title = stringResource(
            R.string.confirm_all_userd_data_deletion,
            stringResource(R.string.all_of_your_data)
        ),
        description = stringResource(R.string.final_deletion_warning),
        visible = deleteAllDataModalFinalVisible,
        dismiss = { deleteAllDataModalFinalVisible = false },
        onDelete = {
            onDeleteAllUserData()
        }
    )

    DeleteModal(
        title = stringResource(R.string.delete_all_cloud_data_question),
        description = stringResource(
            R.string.delete_all_user_cloud_data_warning,
            stringResource(R.string.your_account)
        ),
        visible = deleteCloudDataModalVisible,
        dismiss = { deleteCloudDataModalVisible = false },
        onDelete = {
            onDeleteCloudUserData()
            deleteCloudDataModalVisible = false
        }
    )

    ProgressModal(
        title = stringResource(R.string.exporting_data),
        description = stringResource(R.string.exporting_data_description),
        visible = progressState
    )
}

@Composable
private fun StartDateOfMonth(
    startDateOfMonth: Int,
    onClick: () -> Unit
) {
    SettingsRow(onClick = onClick) {
        SettingsRowText(
            icon = R.drawable.ic_custom_calendar_m,
            text = stringResource(R.string.start_date_of_month),
            iconPadding = 2.dp,
            modifier = Modifier.weight(1f),
        )
        // the day of the month as a split-flap tally
        SplitFlapCounter(value = startDateOfMonth)
    }
}

@Composable
private fun CustomFeatures(
    onClick: () -> Unit
) {
    SettingsRow(onClick = onClick) {
        SettingsRowText(
            icon = R.drawable.ic_custom_programming_m,
            text = stringResource(R.string.advanced_features),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun IvyTelegram() {
    val rootActivity = rootScreen()
    SettingsPrimaryButton(
        icon = R.drawable.ic_telegram_24dp,
        text = stringResource(R.string.ivy_telegram),
        iconPadding = 10.dp
    ) {
        rootActivity.openUrlInBrowser(Constants.URL_IVY_TELEGRAM_INVITE)
    }
}

@Composable
private fun HelpCenter() {
    val uriHandler = LocalUriHandler.current
    SettingsDefaultButton(
        icon = R.drawable.ic_custom_education_m,
        text = stringResource(R.string.help_center),
    ) {
        uriHandler.openUri(Constants.URL_HELP_CENTER)
    }
}

@Composable
private fun ReportBug() {
    val uriHandler = LocalUriHandler.current
    SettingsDefaultButton(
        icon = R.drawable.ic_vue_dev_arrow,
        text = stringResource(R.string.report_bug),
        iconPadding = 10.dp,
    ) {
        uriHandler.openUri(Constants.URL_GITHUB_NEW_ISSUE)
    }
}

@Composable
private fun RequestFeature(
    onClick: () -> Unit
) {
    SettingsDefaultButton(
        icon = R.drawable.ic_custom_programming_m,
        text = stringResource(R.string.request_a_feature),
    ) {
        onClick()
    }
}

@Composable
private fun ContactSupport() {
    val rootActivity = rootScreen()
    SettingsDefaultButton(
        icon = R.drawable.ic_support,
        text = stringResource(R.string.contact_support),
    ) {
        rootActivity.openUrlInBrowser(Constants.URL_IVY_TELEGRAM_INVITE)
    }
}

@Composable
private fun Releases(nav: Navigation) {
    SettingsDefaultButton(
        icon = R.drawable.ic_vue_money_tag,
        text = stringResource(R.string.releases),
        iconPadding = 8.dp
    ) {
        nav.navigateTo(ReleasesScreen)
    }
}

@Composable
private fun Contributors(nav: Navigation) {
    SettingsDefaultButton(
        icon = R.drawable.ic_vue_people_people,
        text = stringResource(R.string.project_contributors),
        iconPadding = 8.dp
    ) {
        nav.navigateTo(ContributorsScreen)
    }
}

@Composable
private fun Attributions() {
    val nav = navigation()

    SettingsDefaultButton(
        icon = R.drawable.ic_vue_location_global,
        text = stringResource(R.string.attributions),
        iconPadding = 6.dp
    ) {
        nav.navigateTo(AttributionsScreen)
    }
}

@Composable
private fun AppThemeButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit
) {
    SettingsPrimaryButton(
        icon = icon,
        text = label,
        iconPadding = 6.dp,
        description = stringResource(R.string.tap_to_switch_theme),
        onClick = onClick
    )
}

@Composable
private fun AppSwitch(
    lockApp: Boolean,
    onSetLockApp: (Boolean) -> Unit,
    text: String,
    icon: Int,
    description: String = "",
    haptic: HapticKind? = HapticKind.TICK,
) {
    val onToggle = hapticOnValue(haptic, onSetLockApp)
    SettingsRow(
        onClick = { onToggle(!lockApp) },
        haptic = null, // the toggle plays its own haptic
    ) {
        SettingsRowText(
            icon = icon,
            text = text,
            description = description,
            modifier = Modifier.weight(1f),
        )
        // a physical rocker: knob + LED, ticks on every flip
        RockerSwitch(checked = lockApp, onCheckedChange = onSetLockApp)
    }
}

@Composable
private fun AccountCard(
    nameLocalAccount: String?,
    onCardClick: () -> Unit
) {
    NeoCard(
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onCardClick))
            .testTag("settings_profile_card"),
        contentPadding = NeoSpace.X4,
    ) {
        NeoLabel(stringResource(R.string.account_uppercase))
        AccountCardLocalAccount(name = nameLocalAccount)
    }
}

@Composable
private fun AccountCardLocalAccount(
    name: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IvyIconScaled(
            icon = R.drawable.ic_local_account,
            iconScale = IconScale.M
        )
        Spacer(Modifier.width(12.dp))
        Text(
            modifier = Modifier
                .weight(1f)
                .testTag("local_account_name"),
            text = if (!name.isNullOrBlank()) name else stringResource(R.string.anonymous),
            style = Neo.type.section.copy(color = Neo.colors.text),
        )
    }
}

@Composable
private fun ExportCSV(
    onExportToCSV: () -> Unit
) {
    SettingsDefaultButton(
        icon = R.drawable.ic_vue_pc_printer,
        text = stringResource(R.string.export_to_csv),
        iconPadding = 6.dp,
        description = stringResource(R.string.do_not_use_for_backup_purposes)
    ) {
        onExportToCSV()
    }
}

@Composable
private fun TCAndPrivacyPolicy() {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NeoSpace.Screen),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        NeoChipButton(
            text = stringResource(R.string.terms_conditions),
            onClick = { uriHandler.openUri(Constants.URL_TC) },
            modifier = Modifier.weight(1f),
        )
        NeoChipButton(
            text = stringResource(R.string.privacy_policy),
            onClick = { uriHandler.openUri(Constants.URL_PRIVACY_POLICY) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SettingsPrimaryButton(
    @DrawableRes icon: Int,
    text: String,
    danger: Boolean = false,
    iconPadding: Dp = 0.dp,
    description: String? = null,
    onClick: () -> Unit
) {
    SettingsRow(onClick = onClick, haptic = if (danger) HapticKind.WARNING else HapticKind.CLICK) {
        SettingsRowText(
            icon = icon,
            text = text,
            description = description.orEmpty(),
            iconPadding = iconPadding,
            tint = if (danger) Neo.colors.outflow else Neo.colors.text,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SettingsRow(
    onClick: (() -> Unit)?,
    haptic: HapticKind? = HapticKind.CLICK,
    content: @Composable RowScope.() -> Unit
) {
    val onRowClick = hapticOnClick(haptic) { onClick?.invoke() }
    Row(
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen)
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .clip(NeoShapes.Row)
            .background(Neo.colors.surface, NeoShapes.Row)
            .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Row)
            .thenIf(onClick != null) {
                clickable(role = Role.Button, onClick = onRowClick)
            }
            .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        content()
    }
}

/** Icon + title (+ description) of a settings row, tinted [tint]. */
@Composable
private fun SettingsRowText(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    description: String = "",
    iconPadding: Dp = 0.dp,
    tint: Color = Neo.colors.text,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IvyIconScaled(
            icon = icon,
            tint = tint,
            iconScale = IconScale.M,
            padding = iconPadding
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.padding(vertical = NeoSpace.X2)) {
            Text(
                text = text,
                style = Neo.type.bodyMedium.copy(color = tint),
            )
            if (description.isNotEmpty()) {
                Text(
                    text = description,
                    style = Neo.type.caption.copy(color = Neo.colors.muted),
                )
            }
        }
    }
}

private val RowMinHeight = 64.dp



@Composable
private fun CurrencyButton(
    currency: String,
    onClick: () -> Unit
) {
    SettingsRow(onClick = onClick) {
        SettingsRowText(
            icon = R.drawable.ic_currency,
            text = stringResource(R.string.set_currency),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = currency,
            style = Neo.type.section.copy(color = Neo.colors.text),
        )
    }
}

@Composable
private fun SettingsSectionDivider(
    text: String,
    danger: Boolean = false
) {
    Column {
        Spacer(Modifier.height(32.dp))
        NeoLabel(
            text = text,
            color = if (danger) Neo.colors.outflow else Neo.colors.muted,
            modifier = Modifier.padding(start = NeoSpace.Screen),
        )
    }
}

@Composable
private fun SettingsDefaultButton(
    @DrawableRes icon: Int,
    text: String,
    iconPadding: Dp = 0.dp,
    description: String? = null,
    onClick: () -> Unit,
) {
    SettingsPrimaryButton(
        icon = icon,
        text = text,
        iconPadding = iconPadding,
        description = description,
        onClick = onClick,
    )
}

@ExperimentalFoundationApi
@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            nameLocalAccount = null,
            theme = Theme.AUTO,
            onSwitchTheme = {},
            lockApp = false,
            currencyCode = "BGN",
            onSetCurrency = {},
            languageOptionVisible = true
        )
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
}
