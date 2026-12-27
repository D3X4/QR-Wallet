package io.github.d3x4.qrwallet.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.d3x4.qrwallet.data.Countries
import io.github.d3x4.qrwallet.data.MetaKeys
import io.github.d3x4.qrwallet.data.PayloadBuilder
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrTheme
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.SocialPlatform
import io.github.d3x4.qrwallet.qr.ImageStore
import io.github.d3x4.qrwallet.qr.QrGenerator
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrFormScreen(
    editing: QrItem?,
    onSave: (QrItem, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNew = editing == null
    val draftId = remember(editing) { editing?.id ?: UUID.randomUUID().toString() }
    val initialMeta = editing?.meta.orEmpty()

    var type by remember { mutableStateOf(editing?.type ?: QrType.UPI) }
    var socialPlatform by remember {
        mutableStateOf(editing?.socialPlatform ?: SocialPlatform.WHATSAPP)
    }
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var theme by remember { mutableStateOf(editing?.theme ?: QrTheme.CLASSIC) }
    var icon by remember {
        mutableStateOf(editing?.icon ?: QrIcon.defaultFor(editing?.type ?: QrType.UPI, editing?.socialPlatform))
    }
    var iconTouched by remember { mutableStateOf(editing != null) }
    var iconDroppedWarning by remember { mutableStateOf(false) }

    // UPI
    var upiPaste by remember { mutableStateOf("") }
    var upiPasteError by remember { mutableStateOf<String?>(null) }
    var upiId by remember { mutableStateOf(initialMeta[MetaKeys.UPI_ID].orEmpty()) }
    var upiName by remember { mutableStateOf(initialMeta[MetaKeys.UPI_NAME].orEmpty()) }
    var upiAmount by remember { mutableStateOf(initialMeta[MetaKeys.UPI_AMOUNT].orEmpty()) }
    var upiNote by remember { mutableStateOf(initialMeta[MetaKeys.UPI_NOTE].orEmpty()) }

    // Social (WhatsApp uses PhoneField; others use handle/link)
    var waCountry by remember { mutableStateOf(Countries.byIso(initialMeta[MetaKeys.WA_ISO])) }
    var waPhone by remember { mutableStateOf(initialMeta[MetaKeys.WA_PHONE].orEmpty()) }
    var waMsg by remember { mutableStateOf(initialMeta[MetaKeys.WA_MESSAGE].orEmpty()) }
    var socialHandle by remember { mutableStateOf(initialMeta[MetaKeys.SOCIAL_HANDLE].orEmpty()) }

    // Contact
    var cName by remember { mutableStateOf(initialMeta[MetaKeys.CONTACT_NAME].orEmpty()) }
    var cCountry by remember { mutableStateOf(Countries.byIso(initialMeta[MetaKeys.CONTACT_ISO])) }
    var cPhone by remember { mutableStateOf(initialMeta[MetaKeys.CONTACT_PHONE].orEmpty()) }
    var cEmail by remember { mutableStateOf(initialMeta[MetaKeys.CONTACT_EMAIL].orEmpty()) }
    var cOrg by remember { mutableStateOf(initialMeta[MetaKeys.CONTACT_ORG].orEmpty()) }

    // Location
    var locMode by remember { mutableStateOf(initialMeta[MetaKeys.LOC_MODE] ?: "link") }
    var locLink by remember { mutableStateOf(initialMeta[MetaKeys.LOC_LINK].orEmpty()) }
    var locLat by remember { mutableStateOf(initialMeta[MetaKeys.LOC_LAT].orEmpty()) }
    var locLng by remember { mutableStateOf(initialMeta[MetaKeys.LOC_LNG].orEmpty()) }

    // Link & Text
    var linkUrl by remember { mutableStateOf(initialMeta[MetaKeys.LINK_URL].orEmpty()) }
    var textBody by remember { mutableStateOf(initialMeta[MetaKeys.TEXT_BODY].orEmpty()) }

    // Static Image QR
    var imagePath by remember { mutableStateOf(editing?.imagePath) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val imageGalleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { cropSource = ImageStore.decodeOriented(context, uri) }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) {
            scope.launch { cropSource = ImageStore.decodeOriented(context, uri) }
        }
    }

    val takePhotoPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ImageStore.createCameraCaptureUri(context)
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        }
    }

    var showErrors by remember { mutableStateOf(false) }

    val nameError = if (name.isBlank()) "Name is required" else null
    val isSignedEditing = editing?.isSignedUpi == true

    // Live auto-classification suggestion when pasting a social/UPI/Maps link into Link or Text
    val autoSuggestion = remember(type, linkUrl, textBody) {
        val raw = when (type) {
            QrType.LINK -> linkUrl
            QrType.TEXT -> textBody
            else -> ""
        }
        val detected = if (raw.isNotBlank()) PayloadBuilder.detectScannedQr(raw) else null
        if (detected != null && detected.type != type && detected.type != QrType.TEXT) detected else null
    }

    val typeError: String? = when (type) {
        QrType.UPI -> if (isSignedEditing) null else {
            PayloadBuilder.validateUpiId(upiId)
                ?: PayloadBuilder.validateAmount(upiAmount, required = false)
        }
        QrType.SOCIAL -> if (socialPlatform == SocialPlatform.WHATSAPP) {
            PayloadBuilder.validateWhatsAppPhone(Countries.fullDigits(waCountry, waPhone))
        } else {
            PayloadBuilder.validateSocialHandle(socialPlatform, socialHandle)
        }
        QrType.CONTACT -> if (cName.isBlank()) "Contact name is required" else null
        QrType.LOCATION -> if (locMode == "link") {
            if (locLink.isBlank()) "Paste a Google Maps link" else null
        } else {
            PayloadBuilder.validateCoordinates(locLat, locLng)
        }
        QrType.LINK -> if (linkUrl.isBlank()) "URL is required" else null
        QrType.TEXT -> if (textBody.isBlank()) "Text is required" else null
        QrType.IMAGE -> if (imagePath.isNullOrBlank()) "Pick or capture a QR image" else null
    }

    val previewPayload: String? = if (typeError == null) {
        when (type) {
            QrType.UPI -> if (isSignedEditing) {
                editing!!.payload
            } else if (editing != null && editing.payload.startsWith("upi://pay?", ignoreCase = true) &&
                upiId.trim().equals(editing.meta[MetaKeys.UPI_ID].orEmpty(), ignoreCase = true) &&
                upiName.trim() == editing.meta[MetaKeys.UPI_NAME].orEmpty() &&
                upiNote.trim() == editing.meta[MetaKeys.UPI_NOTE].orEmpty()
            ) {
                PayloadBuilder.withUpiAmount(editing.payload, upiAmount)
            } else {
                PayloadBuilder.buildUpi(upiId, upiName, upiAmount, upiNote)
            }
            QrType.SOCIAL -> if (socialPlatform == SocialPlatform.WHATSAPP) {
                PayloadBuilder.buildWhatsApp(Countries.fullDigits(waCountry, waPhone), waMsg)
            } else {
                PayloadBuilder.buildSocialUrl(socialPlatform, socialHandle)
            }
            QrType.CONTACT -> PayloadBuilder.buildVCard(
                name = cName,
                phone = Countries.fullE164(cCountry, cPhone),
                email = cEmail,
                org = cOrg
            )
            QrType.LOCATION -> if (locMode == "link") {
                PayloadBuilder.normalizeUrl(locLink)
            } else {
                PayloadBuilder.buildLocationCoords(locLat, locLng, name)
            }
            QrType.LINK -> PayloadBuilder.normalizeUrl(linkUrl)
            QrType.TEXT -> textBody.trim()
            QrType.IMAGE -> "image://$draftId"
        }
    } else null

    fun submit() {
        showErrors = true
        val payload = previewPayload ?: return
        if (nameError != null) return

        val meta = when (type) {
            QrType.UPI -> {
                val fixed = upiAmount.trim().isNotEmpty()
                mapOf(
                    MetaKeys.UPI_ID to upiId.trim(),
                    MetaKeys.UPI_NAME to upiName.trim(),
                    MetaKeys.UPI_FIXED to fixed.toString(),
                    MetaKeys.UPI_AMOUNT to if (fixed) upiAmount.trim() else "",
                    MetaKeys.UPI_NOTE to upiNote.trim()
                )
            }
            QrType.SOCIAL -> if (socialPlatform == SocialPlatform.WHATSAPP) {
                mapOf(
                    MetaKeys.SOCIAL_PLATFORM to socialPlatform.name,
                    MetaKeys.WA_ISO to waCountry.iso,
                    MetaKeys.WA_CC to waCountry.dial,
                    MetaKeys.WA_PHONE to Countries.sanitizeLocalNumber(waPhone),
                    MetaKeys.WA_MESSAGE to waMsg.trim()
                )
            } else {
                mapOf(
                    MetaKeys.SOCIAL_PLATFORM to socialPlatform.name,
                    MetaKeys.SOCIAL_HANDLE to socialHandle.trim()
                )
            }
            QrType.CONTACT -> mapOf(
                MetaKeys.CONTACT_NAME to cName.trim(),
                MetaKeys.CONTACT_ISO to cCountry.iso,
                MetaKeys.CONTACT_CC to cCountry.dial,
                MetaKeys.CONTACT_PHONE to Countries.sanitizeLocalNumber(cPhone),
                MetaKeys.CONTACT_EMAIL to cEmail.trim(),
                MetaKeys.CONTACT_ORG to cOrg.trim()
            )
            QrType.LOCATION -> mapOf(
                MetaKeys.LOC_MODE to locMode,
                MetaKeys.LOC_LINK to locLink.trim(),
                MetaKeys.LOC_LAT to locLat.trim(),
                MetaKeys.LOC_LNG to locLng.trim()
            )
            QrType.LINK -> mapOf(MetaKeys.LINK_URL to linkUrl.trim())
            QrType.TEXT -> mapOf(MetaKeys.TEXT_BODY to textBody.trim())
            QrType.IMAGE -> emptyMap()
        }

        val item = QrItem(
            id = draftId,
            name = name.trim(),
            type = type,
            payload = payload,
            createdAt = editing?.createdAt ?: System.currentTimeMillis(),
            meta = meta,
            theme = if (type == QrType.IMAGE) QrTheme.CLASSIC else theme,
            icon = if (iconDroppedWarning) QrIcon.NONE else icon,
            imagePath = if (type == QrType.IMAGE) imagePath else null
        )
        onSave(item, isNew)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New QR" else "Edit QR") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = ::submit) {
                        Icon(Icons.Default.Check, "Save")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isNew) {
                            SectionLabel("For")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(QrType.entries) { candidate ->
                                    FilterChip(
                                        selected = type == candidate,
                                        onClick = {
                                            type = candidate
                                            if (!iconTouched) {
                                                icon = QrIcon.defaultFor(candidate, socialPlatform)
                                            }
                                        },
                                        leadingIcon = {
                                            QrTypeIcon(
                                                type = candidate,
                                                socialPlatform = if (candidate == QrType.SOCIAL) socialPlatform else null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(candidate.label) }
                                    )
                                }
                            }
                        }

                        LabeledInput(
                            title = "Name *",
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "e.g. Chai Shop, Personal Card",
                            error = if (showErrors) nameError else null
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionLabel(
                            if (type == QrType.SOCIAL) "${socialPlatform.label} details" else "${type.label} details"
                        )

            when (type) {
                QrType.UPI -> {
                    if (isNew) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                LabeledInput(
                                    title = "Quick fill from UPI link (optional)",
                                    value = upiPaste,
                                    onValueChange = { upiPaste = it; upiPasteError = null },
                                    placeholder = "upi://pay?pa=name@bank&pn=...",
                                    error = upiPasteError
                                )
                            }
                            TextButton(
                                onClick = {
                                    val parsed = PayloadBuilder.parseUpi(upiPaste)
                                    if (parsed == null) {
                                        upiPasteError = "Not a valid upi://pay link"
                                    } else {
                                        upiId = parsed.upiId
                                        upiName = parsed.payeeName
                                        upiAmount = parsed.amount
                                        upiNote = parsed.note
                                        if (name.isBlank() && parsed.payeeName.isNotBlank()) {
                                            name = parsed.payeeName
                                        }
                                        upiPaste = ""
                                        upiPasteError = null
                                    }
                                },
                                enabled = upiPaste.isNotBlank()
                            ) { Text("Parse") }
                        }
                    }
                    val upiErr = if (isSignedEditing) null else PayloadBuilder.validateUpiId(upiId)
                    val amtErr = if (isSignedEditing) null else PayloadBuilder.validateAmount(upiAmount, required = false)
                    LabeledInput(
                        title = "UPI ID *",
                        value = upiId,
                        onValueChange = { upiId = it },
                        placeholder = "name@bank",
                        error = if (showErrors) upiErr else null
                    )
                    LabeledInput(
                        title = "Payee",
                        value = upiName,
                        onValueChange = { upiName = it },
                        placeholder = "Shop or person name"
                    )
                    LabeledInput(
                        title = "Amount (INR)",
                        value = upiAmount,
                        onValueChange = { upiAmount = it },
                        placeholder = "0.00 (leave empty to ask later)",
                        helper = if (isSignedEditing) "Locked: signed merchant QR keeps original amount" else null,
                        keyboardType = KeyboardType.Decimal,
                        enabled = !isSignedEditing,
                        error = if (showErrors) amtErr else null
                    )
                    LabeledInput(
                        title = "Note (optional)",
                        value = upiNote,
                        onValueChange = { upiNote = it },
                        placeholder = "Payment description"
                    )
                }

                QrType.SOCIAL -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SocialPlatform.entries) { platform ->
                            val iconRes = QrGenerator.presetDrawableRes(platform.iconKey)
                            FilterChip(
                                selected = socialPlatform == platform,
                                onClick = {
                                    socialPlatform = platform
                                    if (!iconTouched) icon = QrIcon.defaultFor(QrType.SOCIAL, platform)
                                },
                                leadingIcon = iconRes?.let { res ->
                                    {
                                        Icon(
                                            painter = painterResource(res),
                                            contentDescription = platform.label,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                label = { Text(platform.label) }
                            )
                        }
                    }

                    if (socialPlatform == SocialPlatform.WHATSAPP) {
                        val waErr = PayloadBuilder.validateWhatsAppPhone(
                            Countries.fullDigits(waCountry, waPhone)
                        )
                        PhoneField(
                            title = socialPlatform.inputTitle,
                            country = waCountry,
                            localNumber = waPhone,
                            onCountryChange = { waCountry = it },
                            onNumberChange = { waPhone = it },
                            placeholder = socialPlatform.placeholder,
                            error = if (showErrors) waErr else null
                        )
                        LabeledInput(
                            title = "Prefilled message (optional)",
                            value = waMsg,
                            onValueChange = { waMsg = it },
                            placeholder = "Hi, I'd like to...",
                            singleLine = false,
                            minLines = 2
                        )
                    } else {
                        val handleErr = PayloadBuilder.validateSocialHandle(socialPlatform, socialHandle)
                        LabeledInput(
                            title = socialPlatform.inputTitle,
                            value = socialHandle,
                            onValueChange = { socialHandle = it },
                            placeholder = socialPlatform.placeholder,
                            helper = "Creates a ${socialPlatform.label} profile/invite QR",
                            error = if (showErrors) handleErr else null
                        )
                    }
                }

                QrType.CONTACT -> {
                    LabeledInput(
                        title = "Full name *",
                        value = cName,
                        onValueChange = { cName = it },
                        placeholder = "Jane Doe",
                        error = if (showErrors && cName.isBlank()) "Contact name is required" else null
                    )
                    PhoneField(
                        title = "Number",
                        country = cCountry,
                        localNumber = cPhone,
                        onCountryChange = { cCountry = it },
                        onNumberChange = { cPhone = it },
                        placeholder = "98765 43210"
                    )
                    LabeledInput(
                        title = "Email",
                        value = cEmail,
                        onValueChange = { cEmail = it },
                        placeholder = "you@example.com",
                        keyboardType = KeyboardType.Email
                    )
                    LabeledInput(
                        title = "Organization",
                        value = cOrg,
                        onValueChange = { cOrg = it },
                        placeholder = "Company or team"
                    )
                }

                QrType.LOCATION -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = locMode == "link",
                            onClick = { locMode = "link" },
                            label = { Text("Maps link") }
                        )
                        FilterChip(
                            selected = locMode == "coords",
                            onClick = { locMode = "coords" },
                            label = { Text("Coordinates") }
                        )
                    }
                    if (locMode == "link") {
                        LabeledInput(
                            title = "Maps *",
                            value = locLink,
                            onValueChange = { locLink = it },
                            placeholder = "Paste Google Maps link",
                            keyboardType = KeyboardType.Uri,
                            error = if (showErrors && locLink.isBlank()) "Paste a Google Maps link" else null
                        )
                    } else {
                        val coordErr = PayloadBuilder.validateCoordinates(locLat, locLng)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                LabeledInput(
                                    title = "Latitude *",
                                    value = locLat,
                                    onValueChange = { locLat = it },
                                    placeholder = "19.0760",
                                    error = if (showErrors && coordErr != null) "" else null
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                LabeledInput(
                                    title = "Longitude *",
                                    value = locLng,
                                    onValueChange = { locLng = it },
                                    placeholder = "72.8777",
                                    error = if (showErrors && coordErr != null) "" else null
                                )
                            }
                        }
                        if (showErrors && coordErr != null) {
                            Text(
                                text = coordErr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                QrType.LINK -> {
                    LabeledInput(
                        title = "URL *",
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        placeholder = "example.com",
                        helper = "https:// is added automatically if missing",
                        keyboardType = KeyboardType.Uri,
                        error = if (showErrors && linkUrl.isBlank()) "URL is required" else null
                    )
                }

                QrType.TEXT -> {
                    LabeledInput(
                        title = "Text *",
                        value = textBody,
                        onValueChange = { textBody = it },
                        placeholder = "Type anything to encode",
                        singleLine = false,
                        minLines = 3,
                        error = if (showErrors && textBody.isBlank()) "Text is required" else null
                    )
                }

                QrType.IMAGE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                imageGalleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("From gallery") }
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val uri = ImageStore.createCameraCaptureUri(context)
                                    pendingCameraUri = uri
                                    cameraCaptureLauncher.launch(uri)
                                } else {
                                    takePhotoPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Take photo") }
                    }
                    if (showErrors && imagePath.isNullOrBlank()) {
                        Text(
                            text = "Pick or capture a QR image",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(
                            text = "Saved statically as PNG (≤ 1024 px). Displayed on a white plate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Auto-detected smart switch chip when user pastes a UPI/Social/Maps URL into Link/Text
            autoSuggestion?.let { detected ->
                val targetLabel = detected.socialPlatform?.let { "Social · ${it.label}" } ?: detected.type.label
                SuggestionChip(
                    onClick = {
                        type = detected.type
                        if (detected.socialPlatform != null) {
                            socialPlatform = detected.socialPlatform
                            socialHandle = detected.meta[MetaKeys.SOCIAL_HANDLE].orEmpty()
                            waPhone = detected.meta[MetaKeys.WA_PHONE].orEmpty()
                            waMsg = detected.meta[MetaKeys.WA_MESSAGE].orEmpty()
                        }
                        when (detected.type) {
                            QrType.UPI -> {
                                upiId = detected.meta[MetaKeys.UPI_ID].orEmpty()
                                upiName = detected.meta[MetaKeys.UPI_NAME].orEmpty()
                                upiAmount = detected.meta[MetaKeys.UPI_AMOUNT].orEmpty()
                                upiNote = detected.meta[MetaKeys.UPI_NOTE].orEmpty()
                            }
                            QrType.LOCATION -> {
                                locMode = detected.meta[MetaKeys.LOC_MODE] ?: "link"
                                locLink = detected.meta[MetaKeys.LOC_LINK].orEmpty()
                                locLat = detected.meta[MetaKeys.LOC_LAT].orEmpty()
                                locLng = detected.meta[MetaKeys.LOC_LNG].orEmpty()
                            }
                            QrType.LINK -> linkUrl = detected.payload
                            else -> Unit
                        }
                        if (!iconTouched) icon = QrIcon.defaultFor(detected.type, detected.socialPlatform)
                        if (name.isBlank()) name = detected.suggestedName
                    },
                    icon = {
                        QrTypeIcon(
                            type = detected.type,
                            socialPlatform = detected.socialPlatform,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Auto-detected $targetLabel · Switch") }
                )
            }
                    }
                }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (type != QrType.IMAGE) {
                        SectionLabel("QR theme")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(QrTheme.entries) { candidate ->
                                val selected = theme == candidate
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { theme = candidate }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(candidate.bgArgb))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color(candidate.fgArgb),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(candidate.fgArgb))
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = candidate.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    SectionLabel(if (type == QrType.IMAGE) "Badge icon (shown below card)" else "Icon inside QR")
                    IconPickerSection(
                        icon = icon,
                        ownerId = draftId,
                        syncKey = "$type:${socialPlatform.name}",
                        onIconChange = { icon = it; iconTouched = true }
                    )
                }
            }

            if (previewPayload != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionLabel("Live preview")
                        QrPreviewBox(
                            payload = previewPayload,
                            contentDescription = "Preview",
                            theme = theme,
                            icon = if (type == QrType.IMAGE) QrIcon.NONE else icon,
                            imagePath = if (type == QrType.IMAGE) imagePath else null,
                            modifier = Modifier.size(192.dp),
                            targetPx = 720,
                            quietZoneModules = 3,
                            onIconDropped = { iconDroppedWarning = it }
                        )
                        if (name.isNotBlank()) {
                            Text(
                                text = name.trim(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (iconDroppedWarning && type != QrType.IMAGE && icon.isActive) {
                            Text(
                                text = "Icon too large for this much content",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = ::submit,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (isNew) "Save QR" else "Update QR", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    cropSource?.let { src ->
        SquareCropDialog(
            bitmap = src,
            title = "Crop QR image",
            onConfirm = { crop ->
                cropSource = null
                scope.launch {
                    val saved = ImageStore.cropAndSavePng(
                        context = context,
                        src = src,
                        crop = crop,
                        subdir = "images",
                        id = draftId,
                        maxPx = ImageStore.MAX_IMAGE_QR_PX
                    )
                    src.recycle()
                    if (saved != null) imagePath = saved
                }
            },
            onDismiss = {
                cropSource = null
                src.recycle()
            }
        )
    }
}

@Composable
private fun LabeledInput(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    error: String? = null,
    helper: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            },
            isError = error != null,
            supportingText = when {
                !error.isNullOrEmpty() -> ({ Text(error) })
                !helper.isNullOrEmpty() -> ({ Text(helper) })
                else -> null
            },
            singleLine = singleLine,
            minLines = minLines,
            maxLines = if (singleLine) 1 else 6,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}
