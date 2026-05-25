package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.InvoiceData
import com.example.model.InvoiceItem
import com.example.model.LogoPreset
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfGenerator {

    fun generateInvoicePdf(context: Context, invoice: InvoiceData): File {
        val pdfDocument = PdfDocument()
        
        // A4 page specification: 595 width x 842 height (in postscript points)
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        // Dynamic typography based on selected InvoiceFontFamily
        val fontType = invoice.fontFamily.typeName
        val typefaceNormal = Typeface.create(fontType, Typeface.NORMAL)
        val typefaceBold = Typeface.create(fontType, Typeface.BOLD)
        val typefaceItalic = Typeface.create(fontType, Typeface.ITALIC)

        // Initialize colors from template style
        val primaryColor = Color.parseColor(invoice.templateStyle.primaryColorHex)
        val secondaryColor = Color.parseColor(invoice.templateStyle.secondaryColorHex)
        val darkGray = Color.parseColor("#263238")
        val mediumGray = Color.parseColor("#546E7A")
        val lightGray = Color.parseColor("#ECEFF1")
        val borderGray = Color.parseColor("#CFD8DC")

        // Draw general layout background border ornaments depending on template style
        drawTemplateAccents(canvas, invoice, primaryColor, secondaryColor)

        // --- DRAW SECURITY WATERMARK BACKDROP ---
        drawWatermarkBackstage(canvas, invoice, primaryColor)

        // y-tracker for positioning sections
        var currentY = 45f

        // --- SECTION 1: HEADER (LOGO + COMPANY DETAILS + INVOICE BRANDING) ---
        val logoSize = 60f
        if (invoice.logoUri != null) {
            drawUserLogo(context, canvas, invoice.logoUri, 40f, currentY, logoSize, primaryColor)
        } else if (invoice.logoPreset != LogoPreset.NONE) {
            drawPresetLogo(canvas, invoice.logoPreset, 40f, currentY, logoSize, primaryColor, secondaryColor, invoice.sellerName)
        }

        // Draw Company Info
        val titlePaint = Paint().apply {
            isAntiAlias = true
            textSize = 15f
            typeface = typefaceBold
            color = darkGray
        }
        val detailPaint = Paint().apply {
            isAntiAlias = true
            textSize = 8.5f
            typeface = typefaceNormal
            color = mediumGray
        }

        // If there's a logo, slide the text to the right, otherwise draw from margin
        val infoStartX = if (invoice.logoUri != null || invoice.logoPreset != LogoPreset.NONE) 115f else 40f
        canvas.drawText(invoice.sellerName.uppercase(), infoStartX, currentY + 16f, titlePaint)
        
        var companyY = currentY + 28f
        val companyText = buildString {
            if (invoice.sellerAddress.isNotEmpty()) append("${invoice.sellerAddress}\n")
            if (invoice.sellerPhone.isNotEmpty() || invoice.sellerEmail.isNotEmpty()) {
                append("${invoice.sellerPhone}  •  ${invoice.sellerEmail}\n")
            }
            if (invoice.sellerWebsite.isNotEmpty()) append(invoice.sellerWebsite)
        }
        companyY = drawMultiLineText(canvas, companyText, infoStartX, companyY, detailPaint, 11f, 250f)

        // Top right - Huge "INVOICE" or "NOTA" text
        val invoiceHeaderPaint = Paint().apply {
            isAntiAlias = true
            textSize = 25f
            typeface = typefaceBold
            color = primaryColor
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("INVOICE", 555f, currentY + 22f, invoiceHeaderPaint)

        // Invoice short meta
        val metaPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9.5f
            typeface = typefaceNormal
            textAlign = Paint.Align.RIGHT
            color = darkGray
        }
        val metaLabelPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9.5f
            typeface = typefaceBold
            textAlign = Paint.Align.RIGHT
            color = primaryColor
        }

        canvas.drawText("Invoice No:", 460f, currentY + 38f, metaLabelPaint)
        canvas.drawText(invoice.invoiceNumber, 555f, currentY + 38f, metaPaint)

        canvas.drawText("Date:", 460f, currentY + 51f, metaLabelPaint)
        canvas.drawText(invoice.issueDate, 555f, currentY + 51f, metaPaint)

        canvas.drawText("Due Date:", 460f, currentY + 64f, metaLabelPaint)
        canvas.drawText(invoice.dueDate, 555f, currentY + 64f, metaPaint)

        // Draw header divider line
        currentY = maxOf(companyY, currentY + logoSize) + 20f
        val linePaint = Paint().apply {
            color = primaryColor
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(40f, currentY, 555f, currentY, linePaint)

        // --- SECTION 2: CLIENT INFO & META GRID ---
        currentY += 20f
        
        // Draw client info block left side
        val sectionTitlePaint = Paint().apply {
            isAntiAlias = true
            textSize = 10f
            typeface = typefaceBold
            color = primaryColor
        }
        
        canvas.drawText("BILLED TO / DITAGIH KEPADA:", 40f, currentY, sectionTitlePaint)
        
        val clientNamePaint = Paint().apply {
            isAntiAlias = true
            textSize = 12f
            typeface = typefaceBold
            color = darkGray
        }
        canvas.drawText(invoice.clientName, 40f, currentY + 16f, clientNamePaint)
        
        val clientDetails = buildString {
            if (invoice.clientAddress.isNotEmpty()) append("${invoice.clientAddress}\n")
            if (invoice.clientPhone.isNotEmpty() || invoice.clientEmail.isNotEmpty()) {
                append("Phone: ${invoice.clientPhone}   |   Email: ${invoice.clientEmail}")
            }
        }
        val clientEndY = drawMultiLineText(canvas, clientDetails, 40f, currentY + 28f, detailPaint, 11f, 320f)

        // Right side of meta block - Payment Status outline stamp
        val statusColor = if (invoice.isPaid) Color.parseColor("#2E7D32") else Color.parseColor("#E65100") // Green vs Warm Orange
        val statusText = if (invoice.isPaid) "LUNAS / PAID" else "BELUM LUNAS"
        
        val statusStampPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = statusColor
        }
        val stampTextPaint = Paint().apply {
            isAntiAlias = true
            textSize = 10f
            typeface = typefaceBold
            color = statusColor
            textAlign = Paint.Align.CENTER
        }
        // Stamp rectangular box
        canvas.drawRoundRect(RectF(415f, currentY - 5f, 555f, currentY + 25f), 4f, 4f, statusStampPaint)
        canvas.drawText(statusText, 485f, currentY + 15f, stampTextPaint)

        currentY = maxOf(clientEndY, currentY + 35f) + 20f

        // --- SECTION 3: PRODUCTS TABLE ---
        // Header band
        val headerBandPaint = Paint().apply {
            color = primaryColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(40f, currentY, 555f, currentY + 22f), 4f, 4f, headerBandPaint)

        // Header text labels
        val bannerTextPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9.5f
            typeface = typefaceBold
            color = Color.WHITE
        }
        canvas.drawText("Product & Services", 50f, currentY + 14f, bannerTextPaint)
        
        bannerTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Qty", 370f, currentY + 14f, bannerTextPaint)
        canvas.drawText("Price", 450f, currentY + 14f, bannerTextPaint)
        canvas.drawText("Total", 545f, currentY + 14f, bannerTextPaint)

        currentY += 22f

        // Draw items
        val itemPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9.5f
            typeface = typefaceNormal
            color = darkGray
        }
        val itemBoldPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9.5f
            typeface = typefaceBold
            color = darkGray
        }
        val rowShadePaint = Paint().apply {
            color = primaryColor
            alpha = 10 // About 4% opacity background graying
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = borderGray
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }

        for (i in invoice.items.indices) {
            val item = invoice.items[i]
            val rowY = currentY + 5f
            
            // Draw row background alternating highlight
            if (i % 2 == 1) {
                canvas.drawRect(RectF(40f, currentY, 555f, currentY + 25f), rowShadePaint)
            }
            
            // Item description
            canvas.drawText(item.name, 50f, rowY + 11f, itemPaint)
            
            // Quantity (right-aligned)
            itemPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(item.quantity.toString(), 370f, rowY + 11f, itemPaint)
            
            // Unit Price (right-aligned)
            val formUnitPrice = formatAmount(item.price, invoice.currency)
            canvas.drawText(formUnitPrice, 450f, rowY + 11f, itemPaint)
            
            // Total Price (right-aligned)
            val formTotalPrice = formatAmount(item.subtotal, invoice.currency)
            canvas.drawText(formTotalPrice, 545f, rowY + 11f, itemBoldPaint)
            
            // Draw light horizontal separator
            canvas.drawLine(40f, currentY + 25f, 555f, currentY + 25f, borderPaint)
            
            itemPaint.textAlign = Paint.Align.LEFT // Reset align
            currentY += 25f
        }

        // --- SECTION 4: BILLING TOTALS ---
        currentY += 12f
        val totalsLabelPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9f
            typeface = typefaceNormal
            color = mediumGray
            textAlign = Paint.Align.RIGHT
        }
        val totalsValuePaint = Paint().apply {
            isAntiAlias = true
            textSize = 9f
            typeface = typefaceNormal
            color = darkGray
            textAlign = Paint.Align.RIGHT
        }

        // Draw subtotal
        canvas.drawText("Subtotal:", 450f, currentY, totalsLabelPaint)
        canvas.drawText(formatAmount(invoice.subtotalProducts, invoice.currency), 545f, currentY, totalsValuePaint)

        // Draw discount if valid
        if (invoice.discountRatePercent > 0) {
            currentY += 14f
            canvas.drawText("Discount (${invoice.discountRatePercent}%):", 450f, currentY, totalsLabelPaint)
            canvas.drawText("- " + formatAmount(invoice.discountAmount, invoice.currency), 545f, currentY, totalsValuePaint)
        }

        // Draw tax if valid
        if (invoice.taxRatePercent > 0) {
            currentY += 14f
            canvas.drawText("Tax / PPN (${invoice.taxRatePercent}%):", 450f, currentY, totalsLabelPaint)
            canvas.drawText("+ " + formatAmount(invoice.taxAmount, invoice.currency), 545f, currentY, totalsValuePaint)
        }

        // Grand Total bar
        currentY += 10f
        val grandTotalBand = Paint().apply {
            color = primaryColor
            alpha = 30 // Soft color highlight band
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(330f, currentY, 555f, currentY + 26f), 4f, 4f, grandTotalBand)

        val totalLabelBold = Paint().apply {
            isAntiAlias = true
            textSize = 11f
            typeface = typefaceBold
            color = primaryColor
            textAlign = Paint.Align.RIGHT
        }
        val totalValueBold = Paint().apply {
            isAntiAlias = true
            textSize = 12f
            typeface = typefaceBold
            color = primaryColor
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("GRAND TOTAL:", 450f, currentY + 17f, totalLabelBold)
        canvas.drawText(formatAmount(invoice.grandTotal, invoice.currency), 545f, currentY + 17f, totalValueBold)

        // --- SECTION 5: TERMS / NOTES & INSTRUCTIONS ---
        // Let's place payment terms card below on the left, starting at same level as general metrics
        var termsY = currentY - (if (invoice.taxRatePercent > 0) 38f else 14f)
        
        val footerHeaderPaint = Paint().apply {
            isAntiAlias = true
            textSize = 9f
            typeface = typefaceBold
            color = primaryColor
        }
        val termsTextPaint = Paint().apply {
            isAntiAlias = true
            textSize = 8.5f
            typeface = typefaceNormal
            color = mediumGray
        }

        // Payment Instructions box
        if (invoice.paymentTerms.isNotEmpty()) {
            canvas.drawText("PAYMENT METHOD / METODE PEMBAYARAN:", 40f, termsY, footerHeaderPaint)
            
            // Outer light container background box
            val cardPaint = Paint().apply {
                color = lightGray
                style = Paint.Style.FILL
            }
            val cardEdgePaint = Paint().apply {
                color = primaryColor
                strokeWidth = 3f
                style = Paint.Style.STROKE
            }
            
            val cardRect = RectF(40f, termsY + 6f, 310f, termsY + 65f)
            canvas.drawRoundRect(cardRect, 4f, 4f, cardPaint)
            // Left heavy colored highlight border
            canvas.drawLine(40f, termsY + 6f, 40f, termsY + 65f, cardEdgePaint)
            
            drawMultiLineText(canvas, invoice.paymentTerms, 50f, termsY + 18f, termsTextPaint, 11f, 250f)
            termsY += 75f
        } else {
            termsY += 15f
        }

        // Terms guidelines notes
        if (invoice.notes.isNotEmpty()) {
            canvas.drawText("NOTES / CATATAN:", 40f, termsY, footerHeaderPaint)
            drawMultiLineText(canvas, invoice.notes, 40f, termsY + 14f, termsTextPaint, 10f, 280f)
        }

        // --- SECTION 6: FOOTER MARKER ---
        val footerLinePaint = Paint().apply {
            color = borderGray
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(40f, 785f, 555f, 785f, footerLinePaint)

        val footerLogoPaint = Paint().apply {
            isAntiAlias = true
            textSize = 8f
            typeface = typefaceBold
            color = mediumGray
        }
        canvas.drawText(invoice.sellerName.uppercase(), 40f, 800f, footerLogoPaint)
        
        val appMarkPaint = Paint().apply {
            isAntiAlias = true
            textSize = 7.5f
            typeface = typefaceNormal
            color = Color.parseColor("#90A4AE")
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Copyright by Pixel & Post.co", 555f, 800f, appMarkPaint)

        // Save progress & export
        pdfDocument.finishPage(page)
        
        val outFile = File(context.cacheDir, "Invoice_${invoice.invoiceNumber.replace("/", "_").replace("\\", "_")}.pdf")
        try {
            val fileOutputStream = FileOutputStream(outFile)
            pdfDocument.writeTo(fileOutputStream)
            fileOutputStream.flush()
            fileOutputStream.close()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            pdfDocument.close()
        }
        
        return outFile
    }

    private fun drawTemplateAccents(canvas: Canvas, invoice: InvoiceData, primaryColor: Int, secondaryColor: Int) {
        val accentPaint = Paint().apply {
            color = primaryColor
            style = Paint.Style.FILL
        }

        when (invoice.templateStyle) {
            com.example.model.InvoiceTemplateStyle.BLUE_ROYAL -> {
                // Top aesthetic band
                canvas.drawRect(0f, 0f, 595f, 6f, accentPaint)
                // Left fine vertical line anchor
                accentPaint.color = secondaryColor
                canvas.drawRect(0f, 0f, 4f, 842f, accentPaint)
            }
            com.example.model.InvoiceTemplateStyle.CHARCOAL_MINIMAL -> {
                // Minimal: Double header line accents
                val linePaint = Paint().apply {
                    color = primaryColor
                    strokeWidth = 1f
                    style = Paint.Style.STROKE
                }
                canvas.drawLine(40f, 20f, 555f, 20f, linePaint)
                canvas.drawLine(40f, 24f, 555f, 24f, linePaint)
            }
            com.example.model.InvoiceTemplateStyle.EMERALD_CREATIVE -> {
                // A creative green block on top-right corners
                val path = Path().apply {
                    moveTo(500f, 0f)
                    lineTo(595f, 0f)
                    lineTo(595f, 70f)
                    close()
                }
                accentPaint.alpha = 150
                canvas.drawPath(path, accentPaint)
                accentPaint.alpha = 255
                canvas.drawRect(0f, 0f, 595f, 5f, accentPaint)
            }
            com.example.model.InvoiceTemplateStyle.COFFEE_WARM -> {
                // Warm boutique: bottom band styled with terracotta brown
                accentPaint.color = secondaryColor
                canvas.drawRect(0f, 832f, 595f, 842f, accentPaint)
                accentPaint.color = primaryColor
                canvas.drawRect(0f, 832f, 150f, 842f, accentPaint)
            }
        }
    }

    private fun drawPresetLogo(canvas: Canvas, preset: LogoPreset, x: Float, y: Float, size: Float, primaryColor: Int, secondaryColor: Int, sellerName: String) {
        val paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }
        
        // Draw background shape for logo: a beautifully rounded square
        paint.color = primaryColor
        val rect = RectF(x, y, x + size, y + size)
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        
        // Draw icon inside the bubble
        paint.color = Color.WHITE
        val iconSize = size * 0.55f
        val offset = (size - iconSize) / 2f
        val lx = x + offset
        val ly = y + offset
        
        val path = Path()
        when (preset) {
            LogoPreset.TEXT_FUTURA -> {
                // White thick outline inside for styling
                val innerOutlinePaint = Paint().apply {
                    isAntiAlias = true
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                }
                val innerRect = RectF(x + 3f, y + 3f, x + size - 3f, y + size - 3f)
                canvas.drawRoundRect(innerRect, 8f, 8f, innerOutlinePaint)

                // Futura Bold miring initials
                val initials = getInitials(sellerName)
                val initialsPaint = Paint().apply {
                    isAntiAlias = true
                    color = Color.WHITE
                    // Simulate Futura with Sans-serif bold italic
                    val sansBoldItalic = Typeface.create("sans-serif", Typeface.BOLD_ITALIC)
                    typeface = sansBoldItalic
                    textSize = if (initials.length >= 3) size * 0.36f else size * 0.44f
                    textAlign = Paint.Align.CENTER
                }
                
                // Draw text perfectly centered in the badge box
                val fontMetrics = initialsPaint.fontMetrics
                val textHeight = fontMetrics.descent - fontMetrics.ascent
                val textOffset = textHeight / 2f - fontMetrics.descent
                canvas.drawText(initials, x + size / 2f, y + size / 2f + textOffset, initialsPaint)
            }
            LogoPreset.RETAIL -> {
                path.moveTo(lx + iconSize * 0.2f, ly + iconSize * 0.35f)
                path.lineTo(lx + iconSize * 0.8f, ly + iconSize * 0.35f)
                path.lineTo(lx + iconSize * 0.75f, ly + iconSize * 0.9f)
                path.lineTo(lx + iconSize * 0.25f, ly + iconSize * 0.9f)
                path.close()
                canvas.drawPath(path, paint)
                
                val handlePaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = Color.WHITE
                }
                canvas.drawArc(RectF(lx + iconSize * 0.3f, ly + iconSize * 0.12f, lx + iconSize * 0.7f, ly + iconSize * 0.45f), 180f, 180f, false, handlePaint)
            }
            LogoPreset.SERVICES -> {
                path.moveTo(lx + iconSize * 0.1f, ly + iconSize * 0.3f)
                path.lineTo(lx + iconSize * 0.9f, ly + iconSize * 0.3f)
                path.lineTo(lx + iconSize * 0.9f, ly + iconSize * 0.85f)
                path.lineTo(lx + iconSize * 0.1f, ly + iconSize * 0.85f)
                path.close()
                canvas.drawPath(path, paint)
                
                val strokePaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = Color.WHITE
                }
                val handlePath = Path().apply {
                    moveTo(lx + iconSize * 0.35f, ly + iconSize * 0.3f)
                    lineTo(lx + iconSize * 0.35f, ly + iconSize * 0.18f)
                    lineTo(lx + iconSize * 0.65f, ly + iconSize * 0.18f)
                    lineTo(lx + iconSize * 0.65f, ly + iconSize * 0.3f)
                }
                canvas.drawPath(handlePath, strokePaint)
                
                val dotPaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.FILL
                    color = secondaryColor
                }
                canvas.drawCircle(lx + iconSize * 0.5f, ly + iconSize * 0.55f, 3.5f, dotPaint)
            }
            LogoPreset.TECH -> {
                path.moveTo(lx + iconSize * 0.35f, ly + iconSize * 0.85f)
                path.lineTo(lx + iconSize * 0.65f, ly + iconSize * 0.85f)
                path.lineTo(lx + iconSize * 0.5f, ly + iconSize * 0.68f)
                path.close()
                
                val screenRect = RectF(lx + iconSize * 0.1f, ly + iconSize * 0.15f, lx + iconSize * 0.9f, ly + iconSize * 0.68f)
                path.addRoundRect(screenRect, 3.5f, 3.5f, Path.Direction.CW)
                canvas.drawPath(path, paint)
                
                val strokePaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = secondaryColor
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val bracketPath = Path().apply {
                    moveTo(lx + iconSize * 0.38f, ly + iconSize * 0.3f)
                    lineTo(lx + iconSize * 0.26f, ly + iconSize * 0.41f)
                    lineTo(lx + iconSize * 0.38f, ly + iconSize * 0.52f)
                    
                    moveTo(lx + iconSize * 0.62f, ly + iconSize * 0.3f)
                    lineTo(lx + iconSize * 0.74f, ly + iconSize * 0.41f)
                    lineTo(lx + iconSize * 0.62f, ly + iconSize * 0.52f)
                }
                canvas.drawPath(bracketPath, strokePaint)
            }
            LogoPreset.CREATIVE -> {
                val bRect = RectF(lx + iconSize * 0.08f, ly + iconSize * 0.08f, lx + iconSize * 0.92f, ly + iconSize * 0.92f)
                canvas.drawOval(bRect, paint)
                
                val spotColors = listOf(0xFFE57373.toInt(), 0xFFFFD54F.toInt(), 0xFF81C784.toInt(), 0xFF64B5F6.toInt())
                val px = listOf(lx + iconSize * 0.3f, lx + iconSize * 0.68f, lx + iconSize * 0.44f, lx + iconSize * 0.62f)
                val py = listOf(ly + iconSize * 0.31f, ly + iconSize * 0.34f, ly + iconSize * 0.68f, ly + iconSize * 0.61f)
                val spotPaint = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }
                for (i in px.indices) {
                    spotPaint.color = spotColors[i]
                    canvas.drawCircle(px[i], py[i], iconSize * 0.09f, spotPaint)
                }
                
                spotPaint.color = secondaryColor
                canvas.drawCircle(lx + iconSize * 0.32f, ly + iconSize * 0.56f, iconSize * 0.08f, spotPaint)
            }
            LogoPreset.FOOD -> {
                val cupRect = RectF(lx + iconSize * 0.16f, ly + iconSize * 0.36f, lx + iconSize * 0.74f, ly + iconSize * 0.84f)
                path.addRoundRect(cupRect, 7f, 7f, Path.Direction.CW)
                canvas.drawPath(path, paint)
                
                val strokePaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 2.8f
                    color = Color.WHITE
                }
                val handleRect = RectF(lx + iconSize * 0.64f, ly + iconSize * 0.44f, lx + iconSize * 0.86f, ly + iconSize * 0.74f)
                canvas.drawArc(handleRect, -90f, 180f, false, strokePaint)
                
                val vaporPath = Path().apply {
                    moveTo(lx + iconSize * 0.32f, ly + iconSize * 0.28f)
                    quadTo(lx + iconSize * 0.36f, ly + iconSize * 0.22f, lx + iconSize * 0.32f, ly + iconSize * 0.15f)
                    
                    moveTo(lx + iconSize * 0.46f, ly + iconSize * 0.28f)
                    quadTo(lx + iconSize * 0.5f, ly + iconSize * 0.22f, lx + iconSize * 0.46f, ly + iconSize * 0.15f)
                    
                    moveTo(lx + iconSize * 0.6f, ly + iconSize * 0.28f)
                    quadTo(lx + iconSize * 0.64f, ly + iconSize * 0.22f, lx + iconSize * 0.6f, ly + iconSize * 0.15f)
                }
                canvas.drawPath(vaporPath, strokePaint)
            }
            else -> {}
        }
    }

    private fun drawUserLogo(context: Context, canvas: Canvas, uriString: String, x: Float, y: Float, size: Float, primaryColor: Int) {
        try {
            val uri = Uri.parse(uriString)
            val inputStream = context.contentResolver.openInputStream(uri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            
            if (originalBitmap != null) {
                val rect = RectF(x, y, x + size, y + size)
                val paint = Paint().apply { isAntiAlias = true }
                
                val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, size.toInt(), size.toInt(), true)
                val shader = BitmapShader(scaledBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                paint.shader = shader
                
                canvas.drawRoundRect(rect, 12f, 12f, paint)
            } else {
                drawPresetLogo(canvas, LogoPreset.CREATIVE, x, y, size, primaryColor, Color.DKGRAY, "")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback preset
            drawPresetLogo(canvas, LogoPreset.SERVICES, x, y, size, primaryColor, Color.DKGRAY, "")
        }
    }

    private fun drawMultiLineText(canvas: Canvas, text: String, x: Float, yStart: Float, paint: Paint, lineHeight: Float, maxLineWidth: Float = 0f): Float {
        var currentY = yStart
        val rawLines = text.split("\n")
        for (rawLine in rawLines) {
            if (rawLine.isEmpty()) {
                currentY += lineHeight / 2
                continue
            }
            val lines = if (maxLineWidth > 0 && paint.measureText(rawLine) > maxLineWidth) {
                wrapLine(rawLine, paint, maxLineWidth)
            } else {
                listOf(rawLine)
            }
            for (line in lines) {
                canvas.drawText(line, x, currentY, paint)
                currentY += lineHeight
            }
        }
        return currentY
    }

    private fun wrapLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()
        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(testLine) <= maxWidth) {
                currentLine.append(if (currentLine.isEmpty()) "" else " ").append(word)
            } else {
                lines.add(currentLine.toString())
                currentLine = StringBuilder(word)
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }
        return lines
    }

    fun formatAmount(amount: Double, currencySymbol: String): String {
        return if (currencySymbol.lowercase().contains("rp")) {
            val formatted = String.format("%,.0f", amount).replace(",", ".")
            "$currencySymbol $formatted"
        } else {
            val formatted = String.format("%,.2f", amount)
            "$currencySymbol $formatted"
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

    private fun drawWatermarkBackstage(canvas: Canvas, invoice: InvoiceData, primaryColor: Int) {
        val cx = 297.5f // center of A4 page width (595f)
        val cy = 421f   // center of A4 page height (842f)
        
        // Watermark paint with extremely high transparency (alpha 12 out of 255 -> 4.7% opacity)
        val watermarkPaint = Paint().apply {
            isAntiAlias = true
            color = primaryColor
            alpha = 11 // Soft, extremely thin watermark
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        
        // 1. Draw large outer concentric circular crest (radius 100f)
        canvas.drawCircle(cx, cy, 100f, watermarkPaint)
        
        // 2. Draw outer concentric rings (radius 108f)
        watermarkPaint.strokeWidth = 0.8f
        canvas.drawCircle(cx, cy, 108f, watermarkPaint)
        
        // 3. Draw a rotated square/diamond behind for geometric styling
        val diamondPath = Path().apply {
            moveTo(cx, cy - 100f)
            lineTo(cx + 100f, cy)
            lineTo(cx, cy + 100f)
            lineTo(cx - 100f, cy)
            close()
        }
        canvas.drawPath(diamondPath, watermarkPaint)

        // 4. Draw brand initials inside using Futura Bold Italic
        val initials = getInitials(invoice.sellerName)
        val textPaint = Paint().apply {
            isAntiAlias = true
            color = primaryColor
            alpha = 13 // Slightly darker for high-contrast legibility of the initials
            typeface = Typeface.create("sans-serif", Typeface.BOLD_ITALIC)
            textSize = if (initials.length >= 3) 50f else 64f
            textAlign = Paint.Align.CENTER
        }
        
        val fontMetrics = textPaint.fontMetrics
        val textOffset = (fontMetrics.descent - fontMetrics.ascent) / 2f - fontMetrics.descent
        canvas.drawText(initials, cx, cy + textOffset, textPaint)
        
        // 5. Draw an elegant subtitle
        val subtitlePaint = Paint().apply {
            isAntiAlias = true
            color = primaryColor
            alpha = 11
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textSize = 7f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.2f
        }
        canvas.drawText("SECURE ORIGINAL INVOICE", cx, cy + 50f, subtitlePaint)
    }

    fun savePdfToPublicDownloads(context: Context, pdfFile: File, userPrefFileName: String? = null): Uri? {
        val finalFileName = userPrefFileName ?: "Invoice_${System.currentTimeMillis()}.pdf"
        try {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalFileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Invoice saved")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Files.getContentUri("external")
            }

            val itemUri = resolver.insert(collectionUri, contentValues)
            if (itemUri != null) {
                resolver.openOutputStream(itemUri)?.use { outStream ->
                    FileInputStream(pdfFile).use { inStream ->
                        inStream.copyTo(outStream)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(itemUri, contentValues, null, null)
                }
                return itemUri
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Fallback to legacy file system write (directories/file copy)
        try {
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetFolder = File(publicDir, "Invoice saved")
            if (!targetFolder.exists()) {
                targetFolder.mkdirs()
            }
            val targetFile = File(targetFolder, finalFileName)
            FileInputStream(pdfFile).use { inStream ->
                FileOutputStream(targetFile).use { outStream ->
                    inStream.copyTo(outStream)
                }
            }
            return Uri.fromFile(targetFile)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }
}
