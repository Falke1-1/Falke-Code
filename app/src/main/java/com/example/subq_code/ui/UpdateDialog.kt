package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.subq_code.data.AppUpdate
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQText

/** Что показать в диалоге обновлений: найденный релиз, «всё актуально» или ошибку. */
sealed interface UpdateDialogState {
    data class Available(val update: AppUpdate) : UpdateDialogState
    data object UpToDate : UpdateDialogState
    data class Failed(val reason: String) : UpdateDialogState
}

/**
 * Карточка обновления поверх чата: список изменений из GitHub Release,
 * кнопка скачивания (открывает APK в браузере) и «Позже».
 */
@Composable
fun UpdateDialog(
    state: UpdateDialogState,
    currentVersion: String,
    onOpenLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SubQGlassDense,
            contentColor = SubQText,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, SubQBorder)
        ) {
            Column(Modifier.padding(20.dp)) {
                when (state) {
                    is UpdateDialogState.Available -> {
                        DialogHeading(
                            s.t(
                                "Вышло обновление v${state.update.version}!",
                                "Update v${state.update.version} is available!"
                            )
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            s.t(
                                "У вас v$currentVersion · на GitHub ${state.update.tagName}",
                                "You have v$currentVersion · GitHub has ${state.update.tagName}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = SubQMuted
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            state.update.notes.ifBlank {
                                s.t("Список изменений не указан.", "No changelog was provided.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SubQText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalEdgeFade()
                                .verticalScroll(rememberScrollState())
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { onOpenLink(state.update.downloadUrl) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SubQAccent,
                                contentColor = SubQBlack
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(s.t("Скачать обновление", "Download update"))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(s.t("Позже", "Later"), color = SubQText)
                        }
                    }

                    UpdateDialogState.UpToDate -> {
                        DialogHeading(s.t("Обновлений нет", "You're up to date"))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            s.t(
                                "Установлена последняя версия v$currentVersion.",
                                "The latest version v$currentVersion is installed."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SubQText
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SubQAccent,
                                contentColor = SubQBlack
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(s.t("Отлично", "Great"))
                        }
                    }

                    is UpdateDialogState.Failed -> {
                        DialogHeading(
                            s.t("Не удалось проверить обновления", "Could not check for updates"),
                            error = true
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            s.t(
                                "${state.reason}\n\nПроверьте подключение к интернету и попробуйте ещё раз.",
                                "${state.reason}\n\nCheck your internet connection and try again."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SubQText
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SubQAccent,
                                contentColor = SubQBlack
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(s.t("Закрыть", "Close"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeading(text: String, error: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = if (error) SubQError else SubQAccent,
            shape = CircleShape,
            modifier = Modifier.size(8.dp)
        ) {}
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            color = if (error) SubQError else SubQText
        )
    }
}
