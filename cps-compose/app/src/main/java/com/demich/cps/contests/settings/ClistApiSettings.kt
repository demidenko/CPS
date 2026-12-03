package com.demich.cps.contests.settings

import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.demich.cps.platforms.api.clist.ClistApiAccess
import com.demich.cps.platforms.api.clist.ClistUrls
import com.demich.cps.platforms.clients.ClistClient
import com.demich.cps.ui.settings.ApiAccessSettingsItem
import com.demich.cps.ui.settings.SettingsContainerScope
import com.demich.cps.ui.theme.cpsColors

@Composable
context(scope: SettingsContainerScope)
fun ClistApiAccessSettingsItem(
    apiAccess: ClistApiAccess?,
    onChange: (ClistApiAccess) -> Unit
) {
    val uriHandler = LocalUriHandler.current

    ApiAccessSettingsItem(
        value = apiAccess,
        itemTitle = "Clist API access",
        itemSubtitle = {
            Text(
                text = it.login,
                fontFamily = FontFamily.Monospace,
                color = cpsColors.content,
                fontSize = 13.sp
            )
        },
        dialogTitle = "clist.by::api",
        fields = listOf(
            "login" to ClistApiAccess::login,
            "api-key" to ClistApiAccess::key,
        ),
        decode = { list ->
            ClistApiAccess(login = list[0], key = list[1])
        },
        onSave = onChange,
        onHelp = {
            uriHandler.openUri(ClistUrls.apiHelp)
        },
        checkBlock = {
            val _ = ClistClient(apiAccess = it).getResource(resourceId = 1)
        }
    )
}
