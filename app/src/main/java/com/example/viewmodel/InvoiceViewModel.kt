package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.InvoiceData
import com.example.model.InvoiceItem
import com.example.model.InvoiceTemplateStyle
import com.example.model.LogoPreset
import com.example.pdf.PdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

sealed interface PdfGenerationState {
    object Idle : PdfGenerationState
    object Generating : PdfGenerationState
    data class Success(val file: File) : PdfGenerationState
    data class Error(val errorMessage: String) : PdfGenerationState
}

enum class ScreenMode {
    BERANDA,
    EDITOR,
    HISTORY
}

class InvoiceViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("invoice_generator_prefs", Context.MODE_PRIVATE)

    private val _invoiceState = MutableStateFlow(InvoiceData())
    val invoiceState: StateFlow<InvoiceData> = _invoiceState.asStateFlow()

    private val _pdfState = MutableStateFlow<PdfGenerationState>(PdfGenerationState.Idle)
    val pdfState: StateFlow<PdfGenerationState> = _pdfState.asStateFlow()

    private val _currentScreen = MutableStateFlow(ScreenMode.BERANDA)
    val currentScreen: StateFlow<ScreenMode> = _currentScreen.asStateFlow()

    private val _waCaptionPaid = MutableStateFlow("Terimakasih sudah order dan pakai jasa di pixel&post")
    val waCaptionPaid: StateFlow<String> = _waCaptionPaid.asStateFlow()

    private val _waCaptionUnpaid = MutableStateFlow("Boleh di cek dulu ya kak invoice nya")
    val waCaptionUnpaid: StateFlow<String> = _waCaptionUnpaid.asStateFlow()

    private val _invoiceHistoryList = MutableStateFlow<List<InvoiceData>>(emptyList())
    val invoiceHistoryList: StateFlow<List<InvoiceData>> = _invoiceHistoryList.asStateFlow()

    init {
        loadSettingsAndHistory()
    }

    private fun loadSettingsAndHistory() {
        val savedPaid = sharedPrefs.getString("wa_caption_paid", "Terimakasih sudah order dan pakai jasa di pixel&post")
        val savedUnpaid = sharedPrefs.getString("wa_caption_unpaid", "Boleh di cek dulu ya kak invoice nya")
        _waCaptionPaid.value = savedPaid ?: "Terimakasih sudah order dan pakai jasa di pixel&post"
        _waCaptionUnpaid.value = savedUnpaid ?: "Boleh di cek dulu ya kak invoice nya"

        val historyJson = sharedPrefs.getString("invoice_history", null)
        val loadedList = mutableListOf<InvoiceData>()
        if (historyJson != null) {
            try {
                val array = JSONArray(historyJson)
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i)
                    if (obj != null) {
                        loadedList.add(InvoiceData.fromJSONObject(obj))
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        _invoiceHistoryList.value = loadedList
    }

    fun setScreen(mode: ScreenMode) {
        _currentScreen.value = mode
    }

    fun updateCaptionTemplates(paid: String, unpaid: String) {
        _waCaptionPaid.value = paid
        _waCaptionUnpaid.value = unpaid
        sharedPrefs.edit()
            .putString("wa_caption_paid", paid)
            .putString("wa_caption_unpaid", unpaid)
            .apply()
    }

    fun saveToHistory(invoice: InvoiceData) {
        val currentList = _invoiceHistoryList.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.id == invoice.id }
        
        if (existingIndex >= 0) {
            currentList[existingIndex] = invoice
        } else {
            val sameNumIndex = currentList.indexOfFirst { it.invoiceNumber == invoice.invoiceNumber }
            if (sameNumIndex >= 0) {
                currentList[sameNumIndex] = invoice.copy(id = currentList[sameNumIndex].id)
            } else {
                currentList.add(0, invoice)
            }
        }
        
        _invoiceHistoryList.value = currentList
        saveHistoryToSharedPrefs(currentList)
    }

    fun deleteInvoiceFromHistory(id: String) {
        val updatedList = _invoiceHistoryList.value.filter { it.id != id }
        _invoiceHistoryList.value = updatedList
        saveHistoryToSharedPrefs(updatedList)
    }

    private fun saveHistoryToSharedPrefs(list: List<InvoiceData>) {
        try {
            val array = JSONArray()
            list.forEach { array.put(it.toJSONObject()) }
            sharedPrefs.edit()
                .putString("invoice_history", array.toString())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun createNewInvoice() {
        val newInvoice = InvoiceData(
            id = java.util.UUID.randomUUID().toString(),
            invoiceNumber = "INV/${System.currentTimeMillis().toString().takeLast(6)}"
        ).copy(currency = "Rp") // Default currency is Rupiah
        _invoiceState.value = newInvoice
        setScreen(ScreenMode.EDITOR)
    }

    fun loadInvoice(invoice: InvoiceData) {
        _invoiceState.value = invoice
        setScreen(ScreenMode.EDITOR)
    }

    fun updateInvoiceNumber(number: String) {
        _invoiceState.update { it.copy(invoiceNumber = number) }
    }

    fun updateDates(issueDate: String, dueDate: String) {
        _invoiceState.update { it.copy(issueDate = issueDate, dueDate = dueDate) }
    }

    fun updateSellerInfo(
        name: String,
        address: String,
        phone: String,
        email: String,
        website: String
    ) {
        _invoiceState.update {
            it.copy(
                sellerName = name,
                sellerAddress = address,
                sellerPhone = phone,
                sellerEmail = email,
                sellerWebsite = website
            )
        }
    }

    fun updateClientInfo(
        name: String,
        address: String,
        phone: String,
        email: String
    ) {
        _invoiceState.update {
            it.copy(
                clientName = name,
                clientAddress = address,
                clientPhone = phone,
                clientEmail = email
            )
        }
    }

    fun updateLogoUri(uriString: String?) {
        _invoiceState.update { 
            it.copy(
                logoUri = uriString,
                logoPreset = if (uriString != null) LogoPreset.NONE else LogoPreset.CREATIVE
            ) 
        }
    }

    fun updateLogoPreset(preset: LogoPreset) {
        _invoiceState.update { it.copy(logoPreset = preset, logoUri = null) }
    }

    fun updateTemplateStyle(style: InvoiceTemplateStyle) {
        _invoiceState.update { it.copy(templateStyle = style) }
    }

    fun updateCurrency(currency: String) {
        _invoiceState.update { it.copy(currency = currency) }
    }

    fun updateTaxRate(taxPercent: Double) {
        _invoiceState.update { it.copy(taxRatePercent = taxPercent) }
    }

    fun updateDiscountRate(discountPercent: Double) {
        _invoiceState.update { it.copy(discountRatePercent = discountPercent) }
    }

    fun updatePaymentTerms(terms: String) {
        _invoiceState.update { it.copy(paymentTerms = terms) }
    }

    fun updateNotes(notes: String) {
        _invoiceState.update { it.copy(notes = notes) }
    }

    fun addItem(item: InvoiceItem) {
        _invoiceState.update {
            val newList = it.items.toMutableList().apply { add(item) }
            it.copy(items = newList)
        }
    }

    fun updateItem(index: Int, updatedItem: InvoiceItem) {
        _invoiceState.update {
            val newList = it.items.toMutableList().apply {
                if (index in indices) {
                    set(index, updatedItem)
                }
            }
            it.copy(items = newList)
        }
    }

    fun removeItem(index: Int) {
        _invoiceState.update {
            val newList = it.items.toMutableList().apply {
                if (index in indices) removeAt(index)
            }
            it.copy(items = newList)
        }
    }

    fun loadDemoTemplate(templateType: Int) {
        val demoInvoices = listOf(
            InvoiceData().copy(currency = "Rp"),
            
            InvoiceData(
                invoiceNumber = "NOTA-KOPI-412",
                issueDate = "25 May 2026",
                dueDate = "Cash on Delivery",
                sellerName = "Kopi Senja & Co",
                sellerAddress = "Jl. Diponegoro No. 88, Bandung",
                sellerPhone = "0811-2233-4455",
                sellerEmail = "hello@kopisenjaco.com",
                sellerWebsite = "www.kopisenjaco.com",
                clientName = "Grup Penikmat Kopi Bandung",
                clientAddress = "Gedung Sate Hall Barat, Bandung",
                clientPhone = "0819-9988-7766",
                clientEmail = "info@penikmatkopi.org",
                items = listOf(
                    InvoiceItem("Kopi Susu Gula Aren Literan", 15, 85000.0),
                    InvoiceItem("Cinnamon Roll Signature", 30, 22000.0),
                    InvoiceItem("Croissant Butter Flaky", 25, 18000.0),
                    InvoiceItem("Biaya Pengiriman Premium (Catering)", 1, 75000.0)
                ),
                logoPreset = LogoPreset.FOOD,
                currency = "Rp",
                taxRatePercent = 11.0,
                discountRatePercent = 10.0,
                templateStyle = InvoiceTemplateStyle.COFFEE_WARM,
                paymentTerms = "Tunai / Cash on Delivery - Kirim ke rekening Mandiri kopi senja.\nAtau QRIS kasir.",
                notes = "Sajian kopi terbaik selalu menemani senjamu. Nikmati!"
            ),
            
            InvoiceData(
                invoiceNumber = "RETAIL/2026/0998",
                issueDate = "25 May 2026",
                dueDate = "01 June 2026",
                sellerName = "Butik Modis Elegan",
                sellerAddress = "ITC Mangga Dua Lt. Dasar Blok B, Jakarta",
                sellerPhone = "0855-4433-2211",
                sellerEmail = "sales@butikmodis.co.id",
                sellerWebsite = "www.butikmodis.co.id",
                clientName = "Nyonya Amanda Silaen",
                clientAddress = "Perumahan Hijau Indah Blok A/4, Tangerang",
                clientPhone = "0812-7000-8000",
                clientEmail = "amanda.silaen@mail.com",
                items = listOf(
                    InvoiceItem("Gamis Silk Premium Floral", 5, 349000.0),
                    InvoiceItem("Hijab Pashmina Ceruty Babydoll", 12, 45000.0),
                    InvoiceItem("Blouse Katun Linen Oversize", 8, 189000.0)
                ),
                logoPreset = LogoPreset.RETAIL,
                currency = "Rp",
                taxRatePercent = 0.0,
                discountRatePercent = 5.0,
                templateStyle = InvoiceTemplateStyle.EMERALD_CREATIVE,
                paymentTerms = "BCA transfer: 888-293-1122 a/n Amanda Butik\nPelunasan sebelum pengiriman.",
                notes = "Terima kasih sudah berbelanja di Butik Modis!"
            ),
            
            InvoiceData(
                invoiceNumber = "TECH/INV/4019",
                issueDate = "25 May 2026",
                dueDate = "25 June 2026",
                sellerName = "Vektor Tekno Global",
                sellerAddress = "Sudirman Tower Lt. 19, Kav 101, Jakarta Pusat",
                sellerPhone = "021-29003888",
                sellerEmail = "projects@vektortekno.com",
                sellerWebsite = "www.vektortekno.com",
                clientName = "PT Nusa Bakti Logistik",
                clientAddress = "Kawasan Industri MM2100 Blok C-3, Cibitung",
                clientPhone = "021-89028833",
                clientEmail = "procure@nusabakti.co.id",
                items = listOf(
                    InvoiceItem("Pengembangan Modul Pelacakan GPS Fleet", 1, 24500000.0),
                    InvoiceItem("Integrasi API Pihak Ketiga & Payment Gateway", 1, 8000000.0),
                    InvoiceItem("Pelatihan Operator & Dokumentasi Sistem", 3, 1500000.0)
                ),
                logoPreset = LogoPreset.TECH,
                currency = "Rp",
                taxRatePercent = 11.0,
                discountRatePercent = 0.0,
                templateStyle = InvoiceTemplateStyle.CHARCOAL_MINIMAL,
                paymentTerms = "Transfer Bank Mandiri: 125-00-1122-3344\nA/N: Vektor Tekno Global.\nTermin 30 Hari Kerja.",
                notes = "Pekerjaan dilindungi NDA. Garansi pemeliharaan 6 bulan berlaku."
            )
        )
        
        val index = templateType.coerceIn(0, demoInvoices.size - 1)
        _invoiceState.value = demoInvoices[index]
        setScreen(ScreenMode.EDITOR) // Automatically change to Editor when a demo is chosen
    }

    fun updateFontFamily(fontFamily: com.example.model.InvoiceFontFamily) {
        _invoiceState.update { it.copy(fontFamily = fontFamily) }
    }

    fun updateIsPaid(isPaid: Boolean) {
        _invoiceState.update { it.copy(isPaid = isPaid) }
    }

    fun compileInvoicePdf(context: Context) {
        _pdfState.value = PdfGenerationState.Generating
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val data = _invoiceState.value
                saveToHistory(data) // Automatically save / update in history upon PDF compile
                val file = PdfGenerator.generateInvoicePdf(context, data)
                _pdfState.value = PdfGenerationState.Success(file)
            } catch (e: Exception) {
                e.printStackTrace()
                _pdfState.value = PdfGenerationState.Error(e.message ?: "Terjadi kesalahan tidak diketahui.")
            }
        }
    }

    fun resetPdfState() {
        _pdfState.value = PdfGenerationState.Idle
    }

    fun sendToWhatsApp(context: Context, file: File, isPaid: Boolean) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, file)
            
            val message = if (isPaid) {
                _waCaptionPaid.value
            } else {
                _waCaptionUnpaid.value
            }
            
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            try {
                val chooser = Intent.createChooser(intent, "Kirim via WhatsApp")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            } catch (e: Exception) {
                val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(fallbackIntent, "Buka dengan aplikasi Lain (WhatsApp tidak terdeteksi)")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun sharePdf(context: Context, file: File) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, file)
            
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            val chooser = Intent.createChooser(intent, "Bagikan Nota/Invoice PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
