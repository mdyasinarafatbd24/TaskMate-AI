package com.taskmate.ai.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taskmate.ai.ai.model.PendingReminderConfirmation
import com.taskmate.ai.data.local.entity.ChatMessageEntity
import com.taskmate.ai.ui.components.SectionCard
import com.taskmate.ai.ui.components.StatusPill
import com.taskmate.ai.ui.theme.ErrorRed
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.SuccessGreen
import com.taskmate.ai.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    messages: List<ChatMessageEntity>,
    isLoading: Boolean,
    isOnline: Boolean,
    isGeminiReady: Boolean,
    statusNotice: String?,
    pendingConfirmation: PendingReminderConfirmation?,
    onSendMessage: (String) -> Unit,
    onConfirmPending: () -> Unit,
    onEditPending: (String) -> Unit,
    onCancelPending: () -> Unit,
    onClearChat: () -> Unit,
    onOpenPermissionFix: () -> Unit,
    onOpenTaskDetail: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
            }
        }
    }

    LaunchedEffect(messages.size, pendingConfirmation) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val promptChips = listOf(
        "আজকের কাজ দেখাও",
        "নতুন রিমাইন্ডার তৈরি করো",
        "আগামীকালের পরিকল্পনা",
        "অসমাপ্ত কাজ দেখাও",
        "আজ রাত ১০টায় আমাকে পানি খাওয়ার কথা মনে করিয়ে দিও",
        "৩০ মিনিট পর আমাকে কাজ শুরু করতে মনে করিয়ে দিও"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("আমার AI সহকারী", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "আপনার কাজ মনে রাখবে, সময়মতো মনে করিয়ে দেবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "চ্যাট পরিষ্কার করুন")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Engine Status Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusNotice ?: when {
                            isGeminiReady -> "Gemini AI ও লোকাল বাংলা পার্সার সংযুক্ত"
                            isOnline -> "লোকাল বাংলা স্মার্ট পার্সার সক্রিয় (Gemini কনফিগার ঐচ্ছিক)"
                            else -> "অফলাইন মোড: ইন্টারনেট ছাড়াই বাংলা রিমাইন্ডার তৈরি হচ্ছে"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (isGeminiReady) "Gemini" else "অফলাইন রেডি",
                        color = if (isGeminiReady) SuccessGreen else PrimaryBlue
                    )
                }
            }

            if (voiceError != null) {
                Text(
                    text = voiceError!!,
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        SectionCard {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text("স্বাগতম! কীভাবে সাহায্য করতে পারি?", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "আপনি বাংলায় বা ইংরেজিতে লিখতে পারেন:\n• “আজ রাত ১০টায় আমাকে ওষুধ খাওয়ার কথা মনে করিয়ে দিও”\n• “আগামীকাল সকাল ৮টায় আমাকে ইংরেজি পড়তে মনে করিয়ে দিও”\n• “প্রতি রাতে ৯টায় আগামীকালের পরিকল্পনা করার কথা মনে করিয়ে দিও”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onOpenPermissionFix = onOpenPermissionFix,
                        onOpenTaskDetail = onOpenTaskDetail
                    )
                }

                if (pendingConfirmation != null) {
                    item {
                        ConfirmationPreviewCard(
                            preview = pendingConfirmation,
                            onConfirm = onConfirmPending,
                            onEdit = {
                                inputText = pendingConfirmation.draft.title
                                onEditPending(pendingConfirmation.draft.title)
                            },
                            onCancel = onCancelPending
                        )
                    }
                }

                if (isLoading) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("চিন্তা করছি ও সময় যাচাই করছি...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Suggested Prompt Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                promptChips.forEach { chip ->
                    AssistChip(
                        onClick = {
                            if (chip == "নতুন রিমাইন্ডার তৈরি করো") {
                                inputText = "৩০ মিনিট পর আমাকে "
                            } else {
                                onSendMessage(chip)
                            }
                        },
                        label = { Text(chip, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            // Input Row
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "রিমাইন্ডার বা কাজের কথা বলুন")
                            }
                            runCatching { voiceLauncher.launch(intent) }.onFailure {
                                voiceError = "এই ডিভাইসে ভয়েস ইনপুট সার্ভিস পাওয়া যায়নি।"
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "ভয়েস ইনপুট", tint = PrimaryBlue)
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("বাংলা বা ইংরেজিতে লিখুন...") },
                        maxLines = 3,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            val text = inputText.trim()
                            if (text.isNotEmpty()) {
                                inputText = ""
                                onSendMessage(text)
                            }
                        },
                        enabled = inputText.isNotBlank() && !isLoading
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "পাঠান", tint = PrimaryBlue)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    onOpenPermissionFix: () -> Unit,
    onOpenTaskDetail: (String) -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (message.cardTitle != null) {
            Card(
                modifier = Modifier.fillMaxWidth(0.92f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (message.isError) ErrorRed.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.dp,
                    if (message.isError) ErrorRed.copy(alpha = 0.4f) else SuccessGreen.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (message.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.AlarmOn,
                            contentDescription = null,
                            tint = if (message.isError) ErrorRed else SuccessGreen
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (message.isError) ErrorRed else SuccessGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text("কাজ: ${message.cardTitle}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    message.cardDateLabel?.let { Text("তারিখ: $it", style = MaterialTheme.typography.bodyMedium) }
                    message.cardTimeLabel?.let { Text("সময়: $it", style = MaterialTheme.typography.bodyMedium) }
                    message.cardAlarmStatus?.let {
                        StatusPill(
                            text = "অবস্থা: $it",
                            color = if (message.isError) WarningAmber else SuccessGreen
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (message.needsPermissionFix) {
                            Button(
                                onClick = onOpenPermissionFix,
                                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("সমস্যা ঠিক করুন")
                            }
                        }
                        if (!message.linkedTaskId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { onOpenTaskDetail(message.linkedTaskId) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("বিস্তারিত দেখুন")
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp
                ),
                color = when {
                    isUser -> PrimaryBlue
                    message.isError -> ErrorRed.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surface
                },
                border = if (!isUser) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Text(
                    text = message.content,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ConfirmationPreviewCard(
    preview: PendingReminderConfirmation,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("রিমাইন্ডার প্রিভিউ", style = MaterialTheme.typography.titleMedium, color = PrimaryBlue, fontWeight = FontWeight.Bold)
            Text("কাজ: ${preview.draft.title}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text("তারিখ: ${preview.dateLabelBn}", style = MaterialTheme.typography.bodyMedium)
            Text("সময়: ${preview.timeLabelBn}", style = MaterialTheme.typography.bodyMedium)
            Text("পুনরাবৃত্তি: ${preview.repeatLabelBn}", style = MaterialTheme.typography.bodyMedium)
            Text("রিমাইন্ডার: ${preview.reminderModeLabelBn}", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("নিশ্চিত করুন")
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("পরিবর্তন করুন")
                }
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("বাতিল করুন")
                }
            }
        }
    }
}
