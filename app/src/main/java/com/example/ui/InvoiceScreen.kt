package com.example.ui

import android.net.Uri
import android.widget.Toast
import com.example.R
import com.example.pdf.PdfGenerator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.model.InvoiceData
import com.example.model.InvoiceItem
import com.example.model.InvoiceTemplateStyle
import com.example.model.LogoPreset
import com.example.viewmodel.InvoiceViewModel
import com.example.viewmodel.PdfGenerationState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceScreen(
    viewModel: InvoiceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val invoiceData by viewModel.invoiceState.collectAsState()
    val pdfState by viewModel.pdfState.collectAsState()
    val currentScreen by viewModel.currentScreen.collectAsState()
    val waCaptionPaid by viewModel.waCaptionPaid.collectAsState()
    val waCaptionUnpaid by viewModel.waCaptionUnpaid.collectAsState()

    when (currentScreen) {
        com.example.viewmodel.ScreenMode.BERANDA -> {
            BerandaScreen(viewModel = viewModel, modifier = modifier)
        }
        com.example.viewmodel.ScreenMode.HISTORY -> {
            HistoryScreen(viewModel = viewModel, modifier = modifier)
        }
        com.example.viewmodel.ScreenMode.EDITOR -> {
            var selectedTab by remember { mutableStateOf(0) } // 0: Form, 1: Live Preview
            var showAddItemDialog by remember { mutableStateOf(false) }
            var showShareOptionsDialog by remember { mutableStateOf(false) }
            var compiledFileToShare by remember { mutableStateOf<java.io.File?>(null) }

            // Document Creator launcher for custom folder save
            val createDocumentLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/pdf")
            ) { uri: Uri? ->
                if (uri != null && compiledFileToShare != null) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { outStream ->
                            java.io.FileInputStream(compiledFileToShare!!).use { inStream ->
                                inStream.copyTo(outStream)
                            }
                        }
                        Toast.makeText(context, "Invoice berhasil disimpan ke folder pilihan Anda!", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Gagal menyimpan: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }

            // Image Picker launcher
            val imagePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.updateLogoUri(uri.toString())
                    Toast.makeText(context, "Logo berhasil dimuat!", Toast.LENGTH_SHORT).show()
                }
            }

            // React to PDF state success to trigger sharing sheet automatically
            LaunchedEffect(pdfState) {
                if (pdfState is PdfGenerationState.Success) {
                    val file = (pdfState as PdfGenerationState.Success).file
                    compiledFileToShare = file
                    
                    // Automatically save a copy to public "Invoice saved" directory
                    val nameSanitized = "Invoice_${invoiceData.invoiceNumber.replace("/", "_").replace("\\", "_")}.pdf"
                    val savedUri = PdfGenerator.savePdfToPublicDownloads(context, file, nameSanitized)
                    if (savedUri != null) {
                        Toast.makeText(context, "Invoice otomatis disimpan ke: Downloads/Invoice saved/!", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "Sukses menyusun PDF!", Toast.LENGTH_SHORT).show()
                    }
                    
                    showShareOptionsDialog = true
                    viewModel.resetPdfState()
                } else if (pdfState is PdfGenerationState.Error) {
                    val error = (pdfState as PdfGenerationState.Error).errorMessage
                    Toast.makeText(context, "Gagal: $error", Toast.LENGTH_LONG).show()
                    viewModel.resetPdfState()
                }
            }

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Column {
                                    Text(
                                        "Invoice Generator",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    )
                                    Text(
                                        "Auto-Template & Ekspor PDF",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { viewModel.setScreen(com.example.viewmodel.ScreenMode.BERANDA) }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Kembali ke Beranda")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                        ),
                        actions = {
                            // Save Button
                            FilledTonalIconButton(
                                onClick = {
                                    viewModel.saveToHistory(invoiceData)
                                    Toast.makeText(context, "Invoice disimpan ke riwayat!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = "Simpan ke Riwayat")
                            }

                            // Reset Button
                            FilledTonalIconButton(
                                onClick = {
                                    viewModel.loadDemoTemplate(0)
                                    Toast.makeText(context, "Data dikosongkan ke draf awal", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset Form")
                            }
                        }
                    )
                },
                modifier = modifier
            ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Tab Selector header
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("1. Isi Data Produk", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("2. Desain & Preview", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }

            // Main Contents with Sliding Tabs effect
            Box(modifier = Modifier.weight(1f)) {
                if (selectedTab == 0) {
                    InvoiceFormView(
                        invoiceData = invoiceData,
                        viewModel = viewModel,
                        onSelectCustomLogo = { imagePickerLauncher.launch("image/*") },
                        onAddItemClick = { showAddItemDialog = true }
                    )
                } else {
                    InvoicePreviewView(
                        invoiceData = invoiceData,
                        viewModel = viewModel
                    )
                }

                // Generative progress loader indicator block
                if (pdfState is PdfGenerationState.Generating) {
                    Dialog(onDismissRequest = {}) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    "Menyusun PDF...",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Menerapkan desain template profesional",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sticky Bottom CTA share action bar
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    // Quick styling row selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Style Template:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InvoiceTemplateStyle.values().forEach { style ->
                                val isSelected = invoiceData.templateStyle == style
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.updateTemplateStyle(style) },
                                    label = { Text(style.title, fontSize = 11.sp) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color(android.graphics.Color.parseColor(style.primaryColorHex)))
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Font Family selection Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Font Invoice:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            com.example.model.InvoiceFontFamily.values().forEach { font ->
                                val isSelected = invoiceData.fontFamily == font
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.updateFontFamily(font) },
                                    label = { Text(font.displayName, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    // Payment status and Rp currency status Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Status Nota:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            
                            ElevatedFilterChip(
                                selected = invoiceData.isPaid,
                                onClick = { viewModel.updateIsPaid(true) },
                                label = { Text("Lunas / Paid", fontSize = 11.sp) },
                                leadingIcon = {
                                    if (invoiceData.isPaid) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(12.dp))
                                    }
                                },
                                colors = FilterChipDefaults.elevatedFilterChipColors(
                                    selectedContainerColor = Color(0xFFE8F5E9),
                                    selectedLabelColor = Color(0xFF2E7D32)
                                )
                            )
                            Spacer(Modifier.width(6.dp))
                            ElevatedFilterChip(
                                selected = !invoiceData.isPaid,
                                onClick = { viewModel.updateIsPaid(false) },
                                label = { Text("Belum Lunas", fontSize = 11.sp) },
                                leadingIcon = {
                                    if (!invoiceData.isPaid) {
                                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(12.dp))
                                    }
                                },
                                colors = FilterChipDefaults.elevatedFilterChipColors(
                                    selectedContainerColor = Color(0xFFFBE9E7),
                                    selectedLabelColor = Color(0xFFE65100)
                                )
                            )
                        }

                        Text(
                            text = "Currency: Rp",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }

                    // Large dynamic actions
                    Button(
                        onClick = { viewModel.compileInvoicePdf(context) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(android.graphics.Color.parseColor(invoiceData.templateStyle.primaryColorHex))
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share, 
                            contentDescription = "Share",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Cetak & Bagikan PDF Nota",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Action selector dialog (WhatsApp versus standard pdf sharing dialog)
        if (showShareOptionsDialog && compiledFileToShare != null) {
            AlertDialog(
                onDismissRequest = { 
                    showShareOptionsDialog = false 
                    compiledFileToShare = null
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SendToMobile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Kirim / Bagikan Invoice", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "PDF Invoice telah berhasil dibuat dan otomatis disimpan ke folder perangkat: Downloads/Invoice saved/ \n\nSilakan pilih tindakan lebih lanjut di bawah:",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Preview Caption Pesan WhatsApp:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                val captionText = if (invoiceData.isPaid) waCaptionPaid else waCaptionUnpaid
                                Text(
                                    text = "\"$captionText\"",
                                    fontSize = 11.sp,
                                    style = androidx.compose.ui.text.TextStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Status Pembayaran: ${if (invoiceData.isPaid) "LUNAS (Auto-Caption 2)" else "BELUM LUNAS (Auto-Caption 1)"}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (invoiceData.isPaid) Color(0xFF2E7D32) else Color(0xFFE65100)
                                )
                            }
                        }
                        
                        Divider(modifier = Modifier.padding(vertical = 6.dp))

                        // Unified Vertical Options Action Buttons
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // 1. Send via WhatsApp
                            Button(
                                onClick = {
                                    viewModel.sendToWhatsApp(context, compiledFileToShare!!, invoiceData.isPaid)
                                    showShareOptionsDialog = false
                                    compiledFileToShare = null
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF25D366) // WA brand green color
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Kirim via WhatsApp", color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            // 2. Save to custom location (SAF Selection)
                            Button(
                                onClick = {
                                    val nameSanitized = "Invoice_${invoiceData.invoiceNumber.replace("/", "_").replace("\\", "_")}.pdf"
                                    createDocumentLauncher.launch(nameSanitized)
                                    showShareOptionsDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Pilih Folder Lain Untuk Simpan", color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            // 3. Shareทั่วไป (Android sheet open)
                            OutlinedButton(
                                onClick = {
                                    viewModel.sharePdf(context, compiledFileToShare!!)
                                    showShareOptionsDialog = false
                                    compiledFileToShare = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Bagikan PDF Secara Umum")
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = {
                            showShareOptionsDialog = false
                            compiledFileToShare = null
                        }
                    ) {
                        Text("Batal")
                    }
                }
            )
        }

        // Inline dialog for insertion
        if (showAddItemDialog) {
            AddItemDialog(
                onDismiss = { showAddItemDialog = false },
                onItemAdded = { name, qty, price ->
                    viewModel.addItem(InvoiceItem(name, qty, price))
                    showAddItemDialog = false
                    Toast.makeText(context, "Produk berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
}
}

@Composable
fun InvoiceFormView(
    invoiceData: InvoiceData,
    viewModel: InvoiceViewModel,
    onSelectCustomLogo: () -> Unit,
    onAddItemClick: () -> Unit
) {
    val scrollState = rememberScrollState()

    var isSellerExpanded by remember { mutableStateOf(false) }
    var isClientExpanded by remember { mutableStateOf(false) }
    var isMetaExpanded by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- PRESET QUICK TESTING HEADER ---
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Presets",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Gunakan Template Demo Siap Pakai",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val demoTitles = listOf("Agensi Kreatif", "Kedai Kopi", "Butik Pakaian", "Korporasi IT")
                    for (i in 0..3) {
                        Button(
                            onClick = { viewModel.loadDemoTemplate(i) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                        ) {
                            Text(
                                demoTitles[i], 
                                fontSize = 9.sp, 
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // --- SECTION 1: LOGO DROP & PRESET CONFIG ---
        Text(
            "LOGO BADGE",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Drag-drop style clickable container
            val strokeColor = MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .drawBehind {
                        drawRoundRect(
                            color = strokeColor,
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(10f, 10f),
                                    0f
                                )
                            )
                        )
                    }
                    .clickable { onSelectCustomLogo() }
                    .testTag("upload_logo_zone"),
                contentAlignment = Alignment.Center
            ) {
                if (invoiceData.logoUri != null) {
                    // Custom uploaded logo
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = invoiceData.logoUri,
                            contentDescription = "Selected logo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(topStart = 8.dp))
                                .clickable { viewModel.updateLogoUri(null) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Delete, "Hapus logo", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                } else if (invoiceData.logoPreset != LogoPreset.NONE) {
                    // Loaded Preset icon
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (invoiceData.logoPreset == LogoPreset.TEXT_FUTURA) {
                            val initials = getInitials(invoiceData.sellerName)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(2.dp)
                                    .border(1.dp, Color.White, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    fontSize = if (initials.length >= 3) 11.sp else 14.sp,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(invoiceData.logoPreset.iconEmoji, fontSize = 28.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Preset Aktif",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // Blank Placeholder
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AddPhotoAlternate,
                            contentDescription = "Select Photo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Drop Logo 📁",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Presets gallery selector
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Atau pilih lambang cepat dari app:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LogoPreset.values().forEach { preset ->
                        if (preset != LogoPreset.NONE) {
                            val isSelected = invoiceData.logoPreset == preset && invoiceData.logoUri == null
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer 
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { viewModel.updateLogoPreset(preset) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.iconEmoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
        }

        // --- SECTION 2: SELLER BUSINESS PROFIL CARD ---
        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                ListItem(
                    headlineContent = { Text("Asal Nota: Profil Bisnis Anda", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    supportingContent = { Text(invoiceData.sellerName, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = {
                        IconButton(onClick = { isSellerExpanded = !isSellerExpanded }) {
                            Icon(
                                imageVector = if (isSellerExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Tampilkan"
                            )
                        }
                    },
                    modifier = Modifier.clickable { isSellerExpanded = !isSellerExpanded }
                )
                
                AnimatedVisibility(visible = isSellerExpanded) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = invoiceData.sellerName,
                            onValueChange = { viewModel.updateSellerInfo(it, invoiceData.sellerAddress, invoiceData.sellerPhone, invoiceData.sellerEmail, invoiceData.sellerWebsite) },
                            label = { Text("Nama Toko/Instansi") },
                            leadingIcon = { Icon(Icons.Default.Business, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = invoiceData.sellerAddress,
                            onValueChange = { viewModel.updateSellerInfo(invoiceData.sellerName, it, invoiceData.sellerPhone, invoiceData.sellerEmail, invoiceData.sellerWebsite) },
                            label = { Text("Alamat") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = invoiceData.sellerPhone,
                                onValueChange = { viewModel.updateSellerInfo(invoiceData.sellerName, invoiceData.sellerAddress, it, invoiceData.sellerEmail, invoiceData.sellerWebsite) },
                                label = { Text("WhatsApp/Telepon") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = invoiceData.sellerEmail,
                                onValueChange = { viewModel.updateSellerInfo(invoiceData.sellerName, invoiceData.sellerAddress, invoiceData.sellerPhone, it, invoiceData.sellerWebsite) },
                                label = { Text("Email Bisnis") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = invoiceData.sellerWebsite,
                            onValueChange = { viewModel.updateSellerInfo(invoiceData.sellerName, invoiceData.sellerAddress, invoiceData.sellerPhone, invoiceData.sellerEmail, it) },
                            label = { Text("Website Bisnis (Opsional)") },
                            leadingIcon = { Icon(Icons.Default.Language, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // --- SECTION 3: CLIENT DESTINATION CARD ---
        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                ListItem(
                    headlineContent = { Text("Tujuan Nota: Ditagih Kepada", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    supportingContent = { Text(invoiceData.clientName, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = {
                        IconButton(onClick = { isClientExpanded = !isClientExpanded }) {
                            Icon(
                                imageVector = if (isClientExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Tampilkan"
                            )
                        }
                    },
                    modifier = Modifier.clickable { isClientExpanded = !isClientExpanded }
                )
                
                AnimatedVisibility(visible = isClientExpanded) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = invoiceData.clientName,
                            onValueChange = { viewModel.updateClientInfo(it, invoiceData.clientAddress, invoiceData.clientPhone, invoiceData.clientEmail) },
                            label = { Text("Nama Pelanggan / Perusahaan") },
                            leadingIcon = { Icon(Icons.Default.Badge, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = invoiceData.clientAddress,
                            onValueChange = { viewModel.updateClientInfo(invoiceData.clientName, it, invoiceData.clientPhone, invoiceData.clientEmail) },
                            label = { Text("Alamat lengkap pelanggan") },
                            leadingIcon = { Icon(Icons.Default.LocationCity, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = invoiceData.clientPhone,
                                onValueChange = { viewModel.updateClientInfo(invoiceData.clientName, invoiceData.clientAddress, it, invoiceData.clientEmail) },
                                label = { Text("No Telepon") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = invoiceData.clientEmail,
                                onValueChange = { viewModel.updateClientInfo(invoiceData.clientName, invoiceData.clientAddress, invoiceData.clientPhone, it) },
                                label = { Text("Email") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // --- SECTION 4: METADATA INFORMATION & CURRENCY ---
        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                ListItem(
                    headlineContent = { Text("Info & Aturan Nota (Pajak/Diskon)", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    supportingContent = { Text("No: ${invoiceData.invoiceNumber} • Pajak: ${invoiceData.taxRatePercent}% • Diskon: ${invoiceData.discountRatePercent}%", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingContent = {
                        IconButton(onClick = { isMetaExpanded = !isMetaExpanded }) {
                            Icon(
                                imageVector = if (isMetaExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Tampilkan"
                            )
                        }
                    },
                    modifier = Modifier.clickable { isMetaExpanded = !isMetaExpanded }
                )
                
                AnimatedVisibility(visible = isMetaExpanded) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = invoiceData.invoiceNumber,
                                onValueChange = { viewModel.updateInvoiceNumber(it) },
                                label = { Text("Nomor Invoice") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = invoiceData.currency,
                                onValueChange = { viewModel.updateCurrency(it) },
                                label = { Text("Mata Uang") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = invoiceData.issueDate,
                                onValueChange = { viewModel.updateDates(it, invoiceData.dueDate) },
                                label = { Text("Tanggal Buat") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = invoiceData.dueDate,
                                onValueChange = { viewModel.updateDates(invoiceData.issueDate, it) },
                                label = { Text("Jatuh Tempo") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Tax rate
                            OutlinedTextField(
                                value = if (invoiceData.taxRatePercent == 0.0) "" else invoiceData.taxRatePercent.toString(),
                                onValueChange = { 
                                    val parsed = it.toDoubleOrNull() ?: 0.0
                                    viewModel.updateTaxRate(parsed)
                                },
                                label = { Text("Pajak / PPN (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            
                            // Discount rate
                            OutlinedTextField(
                                value = if (invoiceData.discountRatePercent == 0.0) "" else invoiceData.discountRatePercent.toString(),
                                onValueChange = { 
                                    val parsed = it.toDoubleOrNull() ?: 0.0
                                    viewModel.updateDiscountRate(parsed)
                                },
                                label = { Text("Diskon (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = invoiceData.paymentTerms,
                            onValueChange = { viewModel.updatePaymentTerms(it) },
                            label = { Text("Panduan Pembayaran (No Rekening / Bank)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        OutlinedTextField(
                            value = invoiceData.notes,
                            onValueChange = { viewModel.updateNotes(it) },
                            label = { Text("Catatan Kaki (Footer Note)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // --- SECTION 5: PRODUCTS LIST ITEMS (STRAY LIST) ---
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "DATA ITEM PRODUK & JASA",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Text(
                    "Daftar item yang tercantum dalam nota",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Button(
                onClick = onAddItemClick,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.Add, "Tambah", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah Item", fontSize = 11.sp)
            }
        }

        // Listed products inside the form
        if (invoiceData.items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.ReceiptLong,
                        contentDescription = "Empty",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Daftar item masih kosong.\nKlik 'Tambah Item' di atas.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                invoiceData.items.forEachIndexed { index, item ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                        ),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { editingItemIndex = index }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${item.quantity}x • ${PdfGenerator.formatAmount(item.price, invoiceData.currency)}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            
                            Spacer(Modifier.width(8.dp))
                            
                            Text(
                                PdfGenerator.formatAmount(item.subtotal, invoiceData.currency),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            
                            // Edit Button
                            IconButton(
                                onClick = { editingItemIndex = index },
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit item",
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            // Delete Button
                            IconButton(
                                onClick = { viewModel.removeItem(index) },
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove item",
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (editingItemIndex != null && editingItemIndex!! in invoiceData.items.indices) {
            EditItemDialog(
                item = invoiceData.items[editingItemIndex!!],
                onDismiss = { editingItemIndex = null },
                onItemUpdated = { name, qty, price ->
                    viewModel.updateItem(editingItemIndex!!, InvoiceItem(name, qty, price))
                    editingItemIndex = null
                }
            )
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
fun InvoicePreviewView(
    invoiceData: InvoiceData,
    viewModel: InvoiceViewModel
) {
    val scrollState = rememberScrollState()
    val primaryColor = Color(android.graphics.Color.parseColor(invoiceData.templateStyle.primaryColorHex))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "LIVE AUTO-TEMPLATE PREVIEW",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = primaryColor,
            letterSpacing = 1.sp,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        Text(
            "Tampilan dinamik instant sebelum diekspor sebagai PDF",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        )

        // Mock paper representing A4
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                .padding(vertical = 1.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Background watermarked security backdrop!
                WatermarkPreviewOverlay(invoiceData = invoiceData, primaryColor = primaryColor)

                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Style band top header based on template style selection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    // Logo representation
                    if (invoiceData.logoUri != null) {
                        AsyncImage(
                            model = invoiceData.logoUri,
                            contentDescription = null,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else if (invoiceData.logoPreset == LogoPreset.TEXT_FUTURA) {
                        val initials = getInitials(invoiceData.sellerName)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(primaryColor)
                                .padding(3.dp)
                                .border(1.dp, Color.White, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                fontSize = if (initials.length >= 3) 14.sp else 18.sp,
                                maxLines = 1
                            )
                        }
                    } else if (invoiceData.logoPreset != LogoPreset.NONE) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(primaryColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(invoiceData.logoPreset.iconEmoji, fontSize = 24.sp)
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            invoiceData.sellerName.uppercase(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.Black
                        )
                        Text(
                            invoiceData.sellerAddress,
                            fontSize = 8.sp,
                            color = Color.DarkGray,
                            lineHeight = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${invoiceData.sellerPhone}  •  ${invoiceData.sellerEmail}",
                            fontSize = 8.sp,
                            color = Color.DarkGray,
                            lineHeight = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            "INVOICE",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = primaryColor
                        )
                        Text(
                            "No: ${invoiceData.invoiceNumber}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = Color.Black
                        )
                    }
                }

                Divider(color = primaryColor, thickness = 1.5.dp)

                Spacer(modifier = Modifier.height(12.dp))

                // Customer / Bill Block representation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "BILLED TO / DITAGIH KE:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = primaryColor
                        )
                        Text(
                            invoiceData.clientName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.Black
                        )
                        Text(
                            invoiceData.clientAddress,
                            fontSize = 8.sp,
                            color = Color.DarkGray,
                            lineHeight = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Phone: ${invoiceData.clientPhone}",
                            fontSize = 8.sp,
                            color = Color.DarkGray
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(start = 12.dp)
                    ) {
                        Text(
                            "DATES & TERMS:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = primaryColor
                        )
                        Row {
                            Text("Date Issued: ", fontSize = 8.sp, color = Color.Gray)
                            Text(invoiceData.issueDate, fontSize = 8.sp, color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                        Row {
                            Text("Due Date: ", fontSize = 8.sp, color = Color.Gray)
                            Text(invoiceData.dueDate, fontSize = 8.sp, color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                        // Stamp open invoice representation
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .border(1.dp, primaryColor, RoundedCornerShape(3.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "OPEN INVOICE",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Table representation
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = primaryColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Product & Services", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(1f))
                        Text("Qty", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.width(30.dp), textAlign = Alignment.CenterHorizontally.let { TextAlign.Right })
                        Text("Price", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.width(62.dp), textAlign = TextAlign.Right)
                        Text("Total", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.width(62.dp), textAlign = TextAlign.Right)
                    }
                }

                // Table records
                if (invoiceData.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Belum ada data item produk", fontSize = 9.sp, color = Color.Gray)
                    }
                } else {
                    invoiceData.items.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (index % 2 == 1) primaryColor.copy(alpha = 0.05f) else Color.Transparent)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                item.name, 
                                fontSize = 8.5.sp, 
                                color = Color.Black, 
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(item.quantity.toString(), fontSize = 8.5.sp, color = Color.Black, modifier = Modifier.width(30.dp), textAlign = TextAlign.Right)
                            Text(PdfGenerator.formatAmount(item.price, invoiceData.currency), fontSize = 8.5.sp, color = Color.Black, modifier = Modifier.width(62.dp), textAlign = TextAlign.Right)
                            Text(PdfGenerator.formatAmount(item.subtotal, invoiceData.currency), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.width(62.dp), textAlign = TextAlign.Right)
                        }
                        Divider(color = Color.LightGray, thickness = 0.5.dp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Calculations summary blocks on the right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Payment options left representation
                    Column(modifier = Modifier.weight(1.1f)) {
                        if (invoiceData.paymentTerms.isNotEmpty()) {
                            Text(
                                "PAYMENT METHOD:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 7.5.sp,
                                color = primaryColor
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .background(Color.LightGray.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
                                    .padding(5.dp)
                            ) {
                                Text(
                                    invoiceData.paymentTerms,
                                    fontSize = 7.sp,
                                    color = Color.DarkGray,
                                    lineHeight = 9.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Calculations right
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Subtotal:", fontSize = 8.5.sp, color = Color.Gray)
                            Text(PdfGenerator.formatAmount(invoiceData.subtotalProducts, invoiceData.currency), fontSize = 8.5.sp, color = Color.Black)
                        }
                        
                        if (invoiceData.discountRatePercent > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Discount (${invoiceData.discountRatePercent}%):", fontSize = 8.5.sp, color = Color.Gray)
                                Text("- " + PdfGenerator.formatAmount(invoiceData.discountAmount, invoiceData.currency), fontSize = 8.5.sp, color = Color.Black)
                            }
                        }

                        if (invoiceData.taxRatePercent > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Tax (${invoiceData.taxRatePercent}%):", fontSize = 8.5.sp, color = Color.Gray)
                                Text("+ " + PdfGenerator.formatAmount(invoiceData.taxAmount, invoiceData.currency), fontSize = 8.5.sp, color = Color.Black)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Grand total highlighting bar representation
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = primaryColor.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOTAL:", fontWeight = FontWeight.Bold, fontSize = 9.sp, color = primaryColor)
                                Text(
                                    PdfGenerator.formatAmount(invoiceData.grandTotal, invoiceData.currency), 
                                    fontWeight = FontWeight.Bold, 
                                    fontSize = 11.sp, 
                                    color = primaryColor
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                
                // Footer details notes
                if (invoiceData.notes.isNotEmpty()) {
                    Divider(color = Color.LightGray, thickness = 0.5.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Catatan: ${invoiceData.notes}",
                        fontSize = 7.5.sp,
                        color = Color.Gray,
                        lineHeight = 9.sp
                    )
                }
            }
        }
    }

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
fun AddItemDialog(
    onDismiss: () -> Unit,
    onItemAdded: (String, Int, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var qtyString by remember { mutableStateOf("1") }
    var priceString by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Receipt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
                Text("Tambah Item Baru", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Produk atau Layanan") },
                    placeholder = { Text("Web coding / Paket Seragam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyString,
                        onValueChange = { qtyString = it },
                        label = { Text("Jumlah (Qty)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )

                    OutlinedTextField(
                        value = priceString,
                        onValueChange = { priceString = it },
                        label = { Text("Harga Satuan") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        placeholder = { Text("150000") },
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyString.toIntOrNull() ?: 1
                    val price = priceString.toDoubleOrNull() ?: 0.0
                    if (name.trim().isNotEmpty()) {
                        onItemAdded(name.trim(), qty, price)
                    }
                },
                enabled = name.isNotEmpty() && priceString.isNotEmpty()
            ) {
                Text("Masukkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun EditItemDialog(
    item: InvoiceItem,
    onDismiss: () -> Unit,
    onItemUpdated: (String, Int, Double) -> Unit
) {
    var name by remember { mutableStateOf(item.name) }
    var qtyString by remember { mutableStateOf(item.quantity.toString()) }
    var priceString by remember { mutableStateOf(item.price.toInt().toString()) } // Clean decimal suffix if integer

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
                Text("Revisi / Edit Item", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Produk atau Layanan") },
                    placeholder = { Text("Web coding / Paket Seragam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyString,
                        onValueChange = { qtyString = it },
                        label = { Text("Jumlah (Qty)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )

                    OutlinedTextField(
                        value = priceString,
                        onValueChange = { priceString = it },
                        label = { Text("Harga Satuan") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        placeholder = { Text("150000") },
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyString.toIntOrNull() ?: 1
                    val price = priceString.toDoubleOrNull() ?: 0.0
                    if (name.trim().isNotEmpty()) {
                        onItemUpdated(name.trim(), qty, price)
                    }
                },
                enabled = name.isNotEmpty() && priceString.isNotEmpty()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BerandaScreen(
    viewModel: InvoiceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val historyList by viewModel.invoiceHistoryList.collectAsState()
    val waCaptionPaid by viewModel.waCaptionPaid.collectAsState()
    val waCaptionUnpaid by viewModel.waCaptionUnpaid.collectAsState()

    var showInfoDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    var edPaid by remember(waCaptionPaid) { mutableStateOf(waCaptionPaid) }
    var edUnpaid by remember(waCaptionUnpaid) { mutableStateOf(waCaptionUnpaid) }

    Scaffold(
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header (Top Section)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 40.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(72.dp),
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Receipt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Pixel & Post",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Invoice Studio Pro",
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Aplikasi pembuat invoice instan, gratis & cepat dengan integrasi kirim WhatsApp",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }

                // Middle Buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Button Buat Invoice Baru
                    Card(
                        onClick = { viewModel.createNewInvoice() },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "Buat Invoice Baru",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Mulai draf invoice atau nota kosongan baru",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    // Button Riwayat Invoice
                    Card(
                        onClick = { viewModel.setScreen(com.example.viewmodel.ScreenMode.HISTORY) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Riwayat Invoice",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    ) {
                                        Text("${historyList.size}", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = "Revisi, bagikan, atau edit invoice yang telah jadi",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }

                // Bottom bar
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left corner layout: Info Button and Settings WA caption side by side
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // "Bagaimana cara menggunakan"
                            FilledTonalIconButton(
                                onClick = { showInfoDialog = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Help, 
                                    contentDescription = "Panduan Aplikasi",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Caption WhatsApp Setting Button side-by-side
                            FilledTonalIconButton(
                                onClick = { 
                                    edPaid = waCaptionPaid
                                    edUnpaid = waCaptionUnpaid
                                    showSettingsDialog = true 
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Message, 
                                    contentDescription = "Caption Template WA",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Right corner copyright - Beautiful Developer Brand Image Logo
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "DEVELOPER PARTNER",
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = R.drawable.pixel_post_logo),
                                contentDescription = "Pixel & Post Developer Logo",
                                modifier = Modifier
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal dialogue 1: Instruction manual
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Panduan Menggunakan Aplikasi", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GuideItem(number = "1", title = "Pilih / Buat Draft", desc = "Pilih 'Buat Invoice Baru' di halaman utama atau pilih model template industri.")
                    GuideItem(number = "2", title = "Isi Detail Invoice", desc = "Isi data klien, item pesanan, nominal harga, pajak, s/d metode pembayaran.")
                    GuideItem(number = "3", title = "Tentukan Style & Font", desc = "Sesuaikan warna branding dan pilih font modern: Roboto (Sans), Warm Serif, dll.")
                    GuideItem(number = "4", title = "Generate PDF & Kirim", desc = "Secara otomatis, invoice tersimpan di riwayat. Watermark 'Copyright by Pixel & Post.co' disematkan di footer kanan bawah PDF.")
                    GuideItem(number = "5", title = "Teruskan ke WhatsApp", desc = "Aplikasi akan menyesuaikan isi pesan WhatsApp dengan status lunas/belum secara otomatis berdasarkan preset Anda.")
                }
            },
            confirmButton = {
                Button(onClick = { showInfoDialog = false }) {
                    Text("Mengerti")
                }
            }
        )
    }

    // Modal dialogue 2: WA Caption template customizer
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Template Caption WhatsApp", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Ubah template pesan pengantar WhatsApp di sini. Template akan disimpan di memori dan tidak akan ter-reset saat aplikasi ditutup.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Text("Caption 1: Jika Belum Lunas", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(
                        value = edUnpaid,
                        onValueChange = { edUnpaid = it },
                        placeholder = { Text("Boleh di cek dulu ya kak invoice nya") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )

                    Text("Caption 2: Jika Lunas/Paid", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF2E7D32))
                    OutlinedTextField(
                        value = edPaid,
                        onValueChange = { edPaid = it },
                        placeholder = { Text("Terimakasih sudah order dan pakai jasa di pixel&post") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateCaptionTemplates(edPaid, edUnpaid)
                        showSettingsDialog = false
                        Toast.makeText(context, "Template disimpan secara permanen!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
fun GuideItem(number: String, title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: InvoiceViewModel,
    modifier: Modifier = Modifier
) {
    val historyList by viewModel.invoiceHistoryList.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    val filteredList = historyList.filter {
        it.invoiceNumber.lowercase().contains(searchQuery.lowercase()) ||
                it.clientName.lowercase().contains(searchQuery.lowercase()) ||
                it.sellerName.lowercase().contains(searchQuery.lowercase())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Riwayat Invoice", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.setScreen(com.example.viewmodel.ScreenMode.BERANDA) }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali ke Beranda")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Search Box and Header Status
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari no invoice, nama klien...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Pencarian tidak ditemukan" else "Daftar riwayat masih kosong",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Coba gunakan kata kunci lainnya" else "Kembali dan buat invoice pertama Anda!",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        if (searchQuery.isEmpty()) {
                            Spacer(Modifier.height(18.dp))
                            Button(onClick = { viewModel.createNewInvoice() }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Buat Invoice Baru")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) {
                    itemsIndexed(filteredList, key = { _, item -> item.id }) { index, invoice ->
                        Card(
                            onClick = { viewModel.loadInvoice(invoice) },
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = invoice.invoiceNumber,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Klien: ${invoice.clientName}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    
                                    // Paid Status Badge
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (invoice.isPaid) Color(0xFFE8F5E9) else Color(0xFFFBE9E7)
                                    ) {
                                        Text(
                                            text = if (invoice.isPaid) "LUNAS" else "BELUM LUNAS",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (invoice.isPaid) Color(0xFF2E7D32) else Color(0xFFE65100),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Total Tagihan", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = PdfGenerator.formatAmount(invoice.grandTotal, invoice.currency),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { viewModel.loadInvoice(invoice) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                                    shape = CircleShape
                                                )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit, 
                                                contentDescription = "Edit / Revisi",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.deleteInvoiceFromHistory(invoice.id) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                                    shape = CircleShape
                                                )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete, 
                                                contentDescription = "Hapus",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getInitials(name: String): String {
    val clean = name.uppercase()
        .replace("PT.", "")
        .replace("PT ", "")
        .replace("CV.", "")
        .replace("CV ", "")
        .replace("&", "")
        .replace("AND", "")
        .replace("CO.", "")
        .replace("CO ", "")
        .replace("LTD", "")
        .trim()
    val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    val initials = when {
        words.size >= 3 -> {
            (words[0].take(1) + words[1].take(1) + words[2].take(1)).uppercase()
        }
        words.size == 2 -> {
            (words[0].take(1) + words[1].take(1)).uppercase()
        }
        words.isNotEmpty() -> {
            words[0].take(minOf(words[0].length, 3)).uppercase()
        }
        else -> "INV"
    }
    return initials
}

@Composable
fun WatermarkPreviewOverlay(
    invoiceData: InvoiceData,
    primaryColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(0.045f),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(240.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = 90.dp.toPx()
            val outerRadius = 97.dp.toPx()
            
            // Concentric circles
            drawCircle(
                color = primaryColor,
                radius = radius,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = primaryColor,
                radius = outerRadius,
                style = Stroke(width = 0.8.dp.toPx())
            )
            
            // Diamond
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - radius)
                lineTo(cx + radius, cy)
                lineTo(cx, cy + radius)
                lineTo(cx - radius, cy)
                close()
            }
            drawPath(
                path = path,
                color = primaryColor,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val initials = getInitials(invoiceData.sellerName)
            Text(
                text = initials,
                color = primaryColor,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                fontSize = if (initials.length >= 3) 44.sp else 54.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "SECURE ORIGINAL INVOICE",
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
