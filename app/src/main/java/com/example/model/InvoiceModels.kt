package com.example.model

import org.json.JSONArray
import org.json.JSONObject

enum class InvoiceTemplateStyle(
    val title: String,
    val description: String,
    val primaryColorHex: String,
    val secondaryColorHex: String,
    val isDarkBackground: Boolean = false
) {
    BLUE_ROYAL(
        "Royal Blue",
        "Kolektif, profesional, corporate & tech-focused",
        "#0288D1", // Dark blue
        "#01579B"
    ),
    CHARCOAL_MINIMAL(
        "Minimalist Slate",
        "Bersih, minimalis, modern, monochrome premium",
        "#37474F", // Dark grey/slate
        "#212121"
    ),
    EMERALD_CREATIVE(
        "Creative Emerald",
        "Segar, dinamis, inovatif untuk FnB & retail",
        "#00897B", // Emerald
        "#004D40"
    ),
    COFFEE_WARM(
        "Terracotta Amber",
        "Hangat, estetik untuk industri kafe, butik & seni",
        "#D84315", // Deep terracotta/orange
        "#5D4037" // Warm brown
    )
}

enum class InvoiceFontFamily(val displayName: String, val typeName: String) {
    ROBOTO("Roboto (Modern Sans)", "sans-serif"),
    ROBOTO_SERIF("Roboto Serif (Warm)", "serif"),
    ROBOTO_MONO("Roboto Mono (Clean Tech)", "monospace"),
    ROBOTO_CONDENSED("Roboto Condensed", "sans-serif-condensed")
}

enum class LogoPreset(
    val title: String,
    val iconEmoji: String,
    val shapeId: Int // index of vector drawables/paths
) {
    RETAIL("Retail & Shop", "🧺", 1),
    SERVICES("Professional Services", "💼", 2),
    TECH("Technology & Dev", "💻", 3),
    CREATIVE("Art & Design", "🎨", 4),
    FOOD("Food & Cafe", "☕", 5),
    TEXT_FUTURA("Futura Text", "🔤", 6),
    NONE("Bypass / No Icon", "🚫", 0)
}

data class InvoiceItem(
    val name: String,
    val quantity: Int,
    val price: Double
) {
    val subtotal: Double
        get() = price * quantity

    fun toJSONObject(): JSONObject {
        return JSONObject().apply {
            put("name", name)
            put("quantity", quantity)
            put("price", price)
        }
    }

    companion object {
        fun fromJSONObject(obj: JSONObject): InvoiceItem {
            return InvoiceItem(
                name = obj.optString("name", ""),
                quantity = obj.optInt("quantity", 1),
                price = obj.optDouble("price", 0.0)
            )
        }
    }
}

data class InvoiceData(
    val id: String = java.util.UUID.randomUUID().toString(),
    val invoiceNumber: String = "INV/2026/001",
    val issueDate: String = "25 May 2026",
    val dueDate: String = "08 Jun 2026",
    
    val sellerName: String = "Purnama Creative Studio",
    val sellerAddress: String = "Grand Galaxy Business No. 5, Bekasi",
    val sellerPhone: String = "0812-8888-9999",
    val sellerEmail: String = "contact@purnamaras.co",
    val sellerWebsite: String = "www.purnamaras.co",
    
    val clientName: String = "PT Sejahtera Sejati",
    val clientAddress: String = "Sudirman Plaza Lt. 12, Jakarta Selatan",
    val clientPhone: String = "021-55566677",
    val clientEmail: String = "billing@sejahterasejati.com",
    
    val items: List<InvoiceItem> = listOf(
        InvoiceItem("Paket Branding Website Premium", 1, 4500000.0),
        InvoiceItem("Desain Konten Sosmed & Feed (Bulanan)", 10, 150000.0),
        InvoiceItem("Hosting Cloud 1 Tahun VPS Mini", 1, 1200000.0)
    ),
    
    val logoUri: String? = null,
    val logoPreset: LogoPreset = LogoPreset.CREATIVE,
    val currency: String = "Rp",
    val taxRatePercent: Double = 10.0, // e.g. 10%
    val discountRatePercent: Double = 5.0, // e.g. 5% override
    val templateStyle: InvoiceTemplateStyle = InvoiceTemplateStyle.BLUE_ROYAL,
    val fontFamily: InvoiceFontFamily = InvoiceFontFamily.ROBOTO,
    val isPaid: Boolean = false,
    val paymentTerms: String = "Transfer Bank Mandiri: 125-00-1122-3344\nA/N: Purnama Creative Studio.\nMohon kirim bukti transfer.",
    val notes: String = "Terima kasih atas kerja sama Anda dengan kami!"
) {
    // Computations
    val subtotalProducts: Double
        get() = items.sumOf { it.subtotal }
        
    val discountAmount: Double
        get() = (subtotalProducts * discountRatePercent) / 100.0
        
    val subtotalAfterDiscount: Double
        get() = subtotalProducts - discountAmount
        
    val taxAmount: Double
        get() = (subtotalAfterDiscount * taxRatePercent) / 100.0
        
    val grandTotal: Double
        get() = subtotalAfterDiscount + taxAmount

    fun toJSONObject(): JSONObject {
        val itemsArray = JSONArray()
        items.forEach { itemsArray.put(it.toJSONObject()) }
        
        return JSONObject().apply {
            put("id", id)
            put("invoiceNumber", invoiceNumber)
            put("issueDate", issueDate)
            put("dueDate", dueDate)
            put("sellerName", sellerName)
            put("sellerAddress", sellerAddress)
            put("sellerPhone", sellerPhone)
            put("sellerEmail", sellerEmail)
            put("sellerWebsite", sellerWebsite)
            put("clientName", clientName)
            put("clientAddress", clientAddress)
            put("clientPhone", clientPhone)
            put("clientEmail", clientEmail)
            put("items", itemsArray)
            put("logoUri", logoUri ?: JSONObject.NULL)
            put("logoPreset", logoPreset.name)
            put("currency", currency)
            put("taxRatePercent", taxRatePercent)
            put("discountRatePercent", discountRatePercent)
            put("templateStyle", templateStyle.name)
            put("fontFamily", fontFamily.name)
            put("isPaid", isPaid)
            put("paymentTerms", paymentTerms)
            put("notes", notes)
        }
    }

    companion object {
        fun fromJSONObject(obj: JSONObject): InvoiceData {
            val itemsList = mutableListOf<InvoiceItem>()
            val itemsArray = obj.optJSONArray("items")
            if (itemsArray != null) {
                for (i in 0 until itemsArray.length()) {
                    val itemObj = itemsArray.optJSONObject(i)
                    if (itemObj != null) {
                        itemsList.add(InvoiceItem.fromJSONObject(itemObj))
                    }
                }
            } else {
                // Return default list if empty
                itemsList.addAll(listOf(
                    InvoiceItem("Paket Branding Website Premium", 1, 4500000.0),
                    InvoiceItem("Desain Konten Sosmed & Feed (Bulanan)", 10, 150000.0),
                    InvoiceItem("Hosting Cloud 1 Tahun VPS Mini", 1, 1200000.0)
                ))
            }

            val presetStr = obj.optString("logoPreset", LogoPreset.CREATIVE.name)
            val preset = try { LogoPreset.valueOf(presetStr) } catch(e: Exception) { LogoPreset.CREATIVE }

            val styleStr = obj.optString("templateStyle", InvoiceTemplateStyle.BLUE_ROYAL.name)
            val style = try { InvoiceTemplateStyle.valueOf(styleStr) } catch(e: Exception) { InvoiceTemplateStyle.BLUE_ROYAL }

            val fontStr = obj.optString("fontFamily", InvoiceFontFamily.ROBOTO.name)
            val font = try { InvoiceFontFamily.valueOf(fontStr) } catch(e: Exception) { InvoiceFontFamily.ROBOTO }

            return InvoiceData(
                id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                invoiceNumber = obj.optString("invoiceNumber", "INV/2026/001"),
                issueDate = obj.optString("issueDate", "25 May 2026"),
                dueDate = obj.optString("dueDate", "08 Jun 2026"),
                sellerName = obj.optString("sellerName", "Purnama Creative Studio"),
                sellerAddress = obj.optString("sellerAddress", "Grand Galaxy Business No. 5, Bekasi"),
                sellerPhone = obj.optString("sellerPhone", "0812-8888-9999"),
                sellerEmail = obj.optString("sellerEmail", "contact@purnamaras.co"),
                sellerWebsite = obj.optString("sellerWebsite", "www.purnamaras.co"),
                clientName = obj.optString("clientName", "PT Sejahtera Sejati"),
                clientAddress = obj.optString("clientAddress", "Sudirman Plaza Lt. 12, Jakarta Selatan"),
                clientPhone = obj.optString("clientPhone", "021-55566677"),
                clientEmail = obj.optString("clientEmail", "billing@sejahterasejati.com"),
                items = itemsList,
                logoUri = if (obj.isNull("logoUri")) null else obj.optString("logoUri", null),
                logoPreset = preset,
                currency = obj.optString("currency", "Rp"),
                taxRatePercent = obj.optDouble("taxRatePercent", 10.0),
                discountRatePercent = obj.optDouble("discountRatePercent", 5.0),
                templateStyle = style,
                fontFamily = font,
                isPaid = obj.optBoolean("isPaid", false),
                paymentTerms = obj.optString("paymentTerms", "Transfer Bank Mandiri: 125-00-1122-3344\nA/N: Purnama Creative Studio.\nMohon kirim bukti transfer."),
                notes = obj.optString("notes", "Terima kasih atas kerja sama Anda dengan kami!")
            )
        }
    }
}

