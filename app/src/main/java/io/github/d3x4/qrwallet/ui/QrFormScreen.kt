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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.material3.Switch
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
import io.github.d3x4.qrwallet.data.QrEcLevel
import io.github.d3x4.qrwallet.data.QrEyeStyle
import io.github.d3x4.qrwallet.data.QrFrameStyle
import io.github.d3x4.qrwallet.data.QrIcon
import io.github.d3x4.qrwallet.data.QrIconSize
import io.github.d3x4.qrwallet.data.QrItem
import io.github.d3x4.qrwallet.data.QrPatternStyle
import io.github.d3x4.qrwallet.data.QrTheme
import io.github.d3x4.qrwallet.data.QrType
import io.github.d3x4.qrwallet.data.SocialPlatform
import io.github.d3x4.qrwallet.qr.ImageStore
import io.github.d3x4.qrwallet.qr.QrGenerator
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    // Wi-Fi
    var wifiSsid by remember { mutableStateOf(initialMeta[MetaKeys.WIFI_SSID].orEmpty()) }
    var wifiPassword by remember { mutableStateOf(initialMeta[MetaKeys.WIFI_PASSWORD].orEmpty()) }
    var wifiSecurity by remember { mutableStateOf(initialMeta[MetaKeys.WIFI_SECURITY] ?: "WPA") }
    var wifiHidden by remember { mutableStateOf(initialMeta[MetaKeys.WIFI_HIDDEN] == "true") }

    // Email & Phone
    var emailTo by remember { mutableStateOf(initialMeta[MetaKeys.EMAIL_TO].orEmpty()) }
    var emailSubject by remember { mutableStateOf(initialMeta[MetaKeys.EMAIL_SUBJECT].orEmpty()) }
    var emailBody by remember { mutableStateOf(initialMeta[MetaKeys.EMAIL_BODY].orEmpty()) }
    var phoneNumber by remember { mutableStateOf(initialMeta[MetaKeys.PHONE_NUMBER].orEmpty()) }

    // Progressive QR customization (all default to classic readable settings)
    var showAdvancedStyle by remember {
        mutableStateOf(
            editing != null && (
                editing.patternStyle != QrPatternStyle.SQUARE ||
                    editing.eyeStyle != QrEyeStyle.SQUARE ||
                    editing.customEyeArgb != null ||
                    editing.iconSize != QrIconSize.MEDIUM ||
                    editing.ecLevel != QrEcLevel.AUTO ||
                    editing.frameStyle != QrFrameStyle.NONE
                )
        )
    }
    var patternStyle by remember { mutableStateOf(editing?.patternStyle ?: QrPatternStyle.SQUARE) }
    var eyeStyle by remember { mutableStateOf(editing?.eyeStyle ?: QrEyeStyle.SQUARE) }
    var customEyeArgb by remember { mutableStateOf(editing?.customEyeArgb) }
    var iconSize by remember { mutableStateOf(editing?.iconSize ?: QrIconSize.MEDIUM) }
    var ecLevel by remember { mutableStateOf(editing?.ecLevel ?: QrEcLevel.AUTO) }
    var frameStyle by remember { mutableStateOf(editing?.frameStyle ?: QrFrameStyle.NONE) }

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
        QrType.EMAIL -> if (emailTo.isBlank() || !emailTo.contains('@')) "Enter a valid email address" else null
        QrType.PHONE -> if (phoneNumber.filter { it.isDigit() }.length < 5) "Enter a valid phone number" else null
        QrType.WIFI -> when {
            wifiSsid.isBlank() -> "Network name (SSID) is required"
            wifiSecurity != "nopass" && wifiPassword.isEmpty() -> "Enter password or choose Open"
            else -> null
        }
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
            QrType.EMAIL -> PayloadBuilder.buildEmail(emailTo, emailSubject, emailBody)
            QrType.PHONE -> PayloadBuilder.buildPhone(phoneNumber)
            QrType.WIFI -> PayloadBuilder.buildWifi(
                ssid = wifiSsid,
                password = wifiPassword,
                security = wifiSecurity,
                hidden = wifiHidden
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
            QrType.WIFI -> mapOf(
                MetaKeys.WIFI_SSID to wifiSsid.trim(),
                MetaKeys.WIFI_PASSWORD to if (wifiSecurity == "nopass") "" else wifiPassword,
                MetaKeys.WIFI_SECURITY to wifiSecurity,
                MetaKeys.WIFI_HIDDEN to wifiHidden.toString()
            )
            QrType.EMAIL -> mapOf(
                MetaKeys.EMAIL_TO to emailTo.trim(),
                MetaKeys.EMAIL_SUBJECT to emailSubject.trim(),
                MetaKeys.EMAIL_BODY to emailBody.trim()
            )
            QrType.PHONE -> mapOf(
                MetaKeys.PHONE_NUMBER to phoneNumber.trim()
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
            imagePath = if (type == QrType.IMAGE) imagePath else null,
            isFavorite = editing?.isFavorite ?: false,
            patternStyle = if (type == QrType.IMAGE) QrPatternStyle.SQUARE else patternStyle,
            eyeStyle = if (type == QrType.IMAGE) QrEyeStyle.SQUARE else eyeStyle,
            customFgArgb = editing?.customFgArgb,
            customBgArgb = editing?.customBgArgb,
            customEyeArgb = if (type == QrType.IMAGE) null else customEyeArgb,
            iconSize = iconSize,
            ecLevel = ecLevel,
            frameStyle = if (type == QrType.IMAGE) QrFrameStyle.NONE else frameStyle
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

                QrType.WIFI -> {
                    LabeledInput(
                        title = "Network name (SSID) *",
                        value = wifiSsid,
                        onValueChange = { wifiSsid = it },
                        placeholder = "HomeWiFi",
                        error = if (showErrors && wifiSsid.isBlank()) "Network name is required" else null
                    )
                    SectionLabel("Security")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("WPA" to "WPA/WPA2/WPA3", "WEP" to "WEP", "nopass" to "Open").forEach { (key, label) ->
                            FilterChip(
                                selected = wifiSecurity == key || (key == "WPA" && wifiSecurity == "SAE"),
                                onClick = { wifiSecurity = key },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (wifiSecurity != "nopass") {
                        LabeledInput(
                            title = "Password *",
                            value = wifiPassword,
                            onValueChange = { wifiPassword = it },
                            placeholder = "Wi-Fi password",
                            error = if (showErrors && wifiPassword.isEmpty()) "Password is required" else null
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Hidden network",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = wifiHidden,
                            onCheckedChange = { wifiHidden = it }
                        )
                    }
                }

                QrType.EMAIL -> {
                    LabeledInput(
                        title = "Email address *",
                        value = emailTo,
                        onValueChange = { emailTo = it },
                        placeholder = "name@example.com",
                        keyboardType = KeyboardType.Email,
                        error = if (showErrors && (emailTo.isBlank() || !emailTo.contains('@'))) "Enter a valid email address" else null
                    )
                    LabeledInput(
                        title = "Subject (optional)",
                        value = emailSubject,
                        onValueChange = { emailSubject = it },
                        placeholder = "Hello"
                    )
                    LabeledInput(
                        title = "Message (optional)",
                        value = emailBody,
                        onValueChange = { emailBody = it },
                        placeholder = "Prefilled message",
                        singleLine = false,
                        minLines = 2
                    )
                }

                QrType.PHONE -> {
                    LabeledInput(
                        title = "Phone number *",
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        placeholder = "+91 98765 43210",
                        keyboardType = KeyboardType.Phone,
                        error = if (showErrors && phoneNumber.filter { it.isDigit() }.length < 5) "Enter a valid phone number" else null
                    )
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
                            QrType.WIFI -> {
                                wifiSsid = detected.meta[MetaKeys.WIFI_SSID].orEmpty()
                                wifiPassword = detected.meta[MetaKeys.WIFI_PASSWORD].orEmpty()
                                wifiSecurity = detected.meta[MetaKeys.WIFI_SECURITY] ?: "WPA"
                                wifiHidden = detected.meta[MetaKeys.WIFI_HIDDEN] == "true"
                            }
                            QrType.CONTACT -> {
                                cName = detected.meta[MetaKeys.CONTACT_NAME].orEmpty()
                                cPhone = detected.meta[MetaKeys.CONTACT_PHONE].orEmpty()
                                cEmail = detected.meta[MetaKeys.CONTACT_EMAIL].orEmpty()
                                cOrg = detected.meta[MetaKeys.CONTACT_ORG].orEmpty()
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

                    if (type != QrType.IMAGE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showAdvancedStyle = !showAdvancedStyle }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Customize pattern, eyes & export",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = if (showAdvancedStyle) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (showAdvancedStyle) {
                            Text("Pattern style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrPatternStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = patternStyle == style,
                                        onClick = { patternStyle = style },
                                        label = { Text(style.label) }
                                    )
                                }
                            }

                            Text("Corner eyes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrEyeStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = eyeStyle == style,
                                        onClick = { eyeStyle = style },
                                        label = { Text(style.label) }
                                    )
                                }
                            }

                            Text("Eye color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val eyeSwatches = listOf(
                                null to "Match",
                                0xFF000000.toInt() to "Black",
                                0xFF0E5E73.toInt() to "Teal",
                                0xFF312E81.toInt() to "Indigo",
                                0xFF0A3622.toInt() to "Forest",
                                0xFF7F1D1D.toInt() to "Crimson"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(eyeSwatches) { (argb, label) ->
                                    val selected = customEyeArgb == argb
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { customEyeArgb = argb }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb ?: theme.fgArgb))
                                                .border(
                                                    width = if (selected) 3.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            if (icon.isActive) {
                                Text("Center icon size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QrIconSize.entries.forEach { sz ->
                                        FilterChip(
                                            selected = iconSize == sz,
                                            onClick = { iconSize = sz },
                                            label = { Text(sz.label) }
                                        )
                                    }
                                }
                            }

                            Text("Error correction", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrEcLevel.entries.forEach { lv ->
                                    FilterChip(
                                        selected = ecLevel == lv,
                                        onClick = { ecLevel = lv },
                                        label = { Text(lv.label) }
                                    )
                                }
                            }

                            Text("Export frame", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrFrameStyle.entries.forEach { fr ->
                                    FilterChip(
                                        selected = frameStyle == fr,
                                        onClick = { frameStyle = fr },
                                        label = { Text(fr.label) }
                                    )
                                }
                            }
                        }
                    }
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
                            customEyeArgb = if (type == QrType.IMAGE) null else customEyeArgb,
                            patternStyle = if (type == QrType.IMAGE) QrPatternStyle.SQUARE else patternStyle,
                            eyeStyle = if (type == QrType.IMAGE) QrEyeStyle.SQUARE else eyeStyle,
                            icon = if (type == QrType.IMAGE) QrIcon.NONE else icon,
                            iconSize = iconSize,
                            ecLevel = ecLevel,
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
