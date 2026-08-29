package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.ui.viewmodel.FarmerWithStats
import com.example.data.WorkEntry
import com.example.data.Payment
import com.example.data.Expense
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {

    private fun formatDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    private fun formatCurrency(amount: Double): String {
        return String.format(Locale.getDefault(), "%,.2f", amount)
    }

    fun exportPendingPaymentsPdf(context: Context, farmers: List<FarmerWithStats>) {
        val pendingList = farmers.filter { it.pendingAmount > 0 }.sortedByDescending { it.pendingAmount }
        if (pendingList.isEmpty()) {
            Toast.makeText(context, "No pending balances to export", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val pdfDocument = PdfDocument()
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            val paint = Paint()
            val textPaint = Paint().apply {
                isAntiAlias = true
                textSize = 10f
                color = Color.BLACK
            }
            
            // Helper function to draw headers on each page
            fun drawPageHeader(canvas: Canvas, pageNum: Int) {
                // Header Background bar
                paint.color = Color.rgb(46, 125, 50) // Forest Green Primary
                canvas.drawRect(40f, 40f, 555f, 75f, paint)

                textPaint.color = Color.WHITE
                textPaint.textSize = 16f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("PENDING PAYMENTS REPORT", 55f, 63f, textPaint)

                textPaint.color = Color.GRAY
                textPaint.textSize = 9f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                canvas.drawText("Generated on: ${formatDate(System.currentTimeMillis())}", 40f, 95f, textPaint)

                // Summary/Totals Info
                val totalPending = pendingList.sumOf { it.pendingAmount }
                textPaint.color = Color.BLACK
                textPaint.textSize = 11f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Total Farmers: ${pendingList.size}", 40f, 115f, textPaint)
                textPaint.color = Color.rgb(198, 40, 40) // Dark Red
                canvas.drawText("Total Outstanding: ₹${formatCurrency(totalPending)}", 350f, 115f, textPaint)

                // Draw Table Header
                paint.color = Color.rgb(230, 240, 230) // Soft light green row
                canvas.drawRect(40f, 135f, 555f, 155f, paint)

                textPaint.color = Color.BLACK
                textPaint.textSize = 10f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("S.No", 50f, 149f, textPaint)
                canvas.drawText("Farmer Name", 90f, 149f, textPaint)
                canvas.drawText("Village", 270f, 149f, textPaint)
                canvas.drawText("Total Billed", 400f, 149f, textPaint)
                canvas.drawText("Outstanding", 480f, 149f, textPaint)

                // Divider line below header
                paint.color = Color.DKGRAY
                paint.strokeWidth = 1f
                canvas.drawLine(40f, 155f, 555f, 155f, paint)
            }

            // Draw first page header
            drawPageHeader(canvas, pageNumber)

            var currentY = 170f
            val itemHeight = 24f
            val bottomMargin = 780f

            pendingList.forEachIndexed { index, item ->
                if (currentY + itemHeight > bottomMargin) {
                    // Draw Footer on current page
                    textPaint.color = Color.GRAY
                    textPaint.textSize = 9f
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    canvas.drawText("Page $pageNumber", 500f, 810f, textPaint)

                    pdfDocument.finishPage(page)

                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas

                    drawPageHeader(canvas, pageNumber)
                    currentY = 170f
                }

                // Row background (alternating light colors)
                if (index % 2 == 1) {
                    paint.color = Color.rgb(245, 245, 245)
                    canvas.drawRect(40f, currentY - 14f, 555f, currentY + 8f, paint)
                }

                textPaint.color = Color.BLACK
                textPaint.textSize = 10f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                
                // Draw S.No
                canvas.drawText("${index + 1}", 50f, currentY, textPaint)
                // Draw Name
                val nameText = if (item.farmer.name.length > 25) item.farmer.name.substring(0, 22) + "..." else item.farmer.name
                canvas.drawText(nameText, 90f, currentY, textPaint)
                // Draw Village
                val villageText = if (item.farmer.village.length > 18) item.farmer.village.substring(0, 15) + "..." else item.farmer.village
                canvas.drawText(villageText, 270f, currentY, textPaint)
                // Draw Total Work
                canvas.drawText("₹${formatCurrency(item.totalWorkAmount)}", 400f, currentY, textPaint)
                
                // Draw Outstanding Amount in Bold Red
                textPaint.color = Color.rgb(198, 40, 40)
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("₹${formatCurrency(item.pendingAmount)}", 480f, currentY, textPaint)

                currentY += itemHeight
            }

            // Draw final footer
            textPaint.color = Color.GRAY
            textPaint.textSize = 9f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Page $pageNumber", 500f, 810f, textPaint)

            pdfDocument.finishPage(page)

            // Save PDF
            val file = File(context.cacheDir, "Pending_Payments_${System.currentTimeMillis()}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            pdfDocument.close()
            outputStream.close()

            // Share PDF
            sharePdfFile(context, file, "Pending Payments Report")

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error generating PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun exportFarmerStatementPdf(
        context: Context,
        farmer: FarmerWithStats,
        works: List<WorkEntry>,
        payments: List<Payment>,
        startDate: Long? = null,
        endDate: Long? = null
    ) {
        val sortedLogs = (works.map { "WORK" to it.date } + payments.map { "PAY" to it.date })
            .sortedBy { it.second } // Order chronologically for a statement!

        try {
            val pdfDocument = PdfDocument()
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            val paint = Paint()
            val textPaint = Paint().apply {
                isAntiAlias = true
                textSize = 10f
                color = Color.BLACK
            }

            fun drawPageHeader(canvas: Canvas, pageNum: Int) {
                // Header Background bar
                paint.color = Color.rgb(33, 150, 243) // Primary Blue
                canvas.drawRect(40f, 40f, 555f, 75f, paint)

                textPaint.color = Color.WHITE
                textPaint.textSize = 16f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("FARMER ACCOUNT STATEMENT", 55f, 63f, textPaint)

                textPaint.color = Color.GRAY
                textPaint.textSize = 9f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                canvas.drawText("Generated on: ${formatDate(System.currentTimeMillis())}", 40f, 95f, textPaint)

                if (startDate != null && endDate != null) {
                    textPaint.color = Color.rgb(33, 150, 243) // Accent blue
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    canvas.drawText("Period: ${formatDate(startDate)} - ${formatDate(endDate)}", 350f, 95f, textPaint)
                }

                // Farmer Details Panel
                paint.color = Color.rgb(240, 244, 248)
                canvas.drawRect(40f, 105f, 555f, 165f, paint)

                textPaint.color = Color.BLACK
                textPaint.textSize = 11f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Name: ${farmer.farmer.name}", 50f, 122f, textPaint)
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText("Village: ${farmer.farmer.village}", 50f, 137f, textPaint)
                canvas.drawText("Phone: ${farmer.farmer.phone}", 50f, 152f, textPaint)

                // Totals Panel inside details card
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.color = Color.BLACK
                canvas.drawText("Total Work: ₹${formatCurrency(farmer.totalWorkAmount)}", 350f, 122f, textPaint)
                textPaint.color = Color.rgb(46, 125, 50) // Green
                canvas.drawText("Total Received: ₹${formatCurrency(farmer.totalPaidAmount)}", 350f, 137f, textPaint)
                textPaint.color = Color.rgb(198, 40, 40) // Red
                canvas.drawText("Balance Due: ₹${formatCurrency(farmer.pendingAmount)}", 350f, 152f, textPaint)

                // Draw Table Header
                paint.color = Color.rgb(230, 235, 245) // Light blue row
                canvas.drawRect(40f, 180f, 555f, 200f, paint)

                textPaint.color = Color.BLACK
                textPaint.textSize = 10f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Date", 50f, 194f, textPaint)
                canvas.drawText("Transaction Description", 140f, 194f, textPaint)
                canvas.drawText("Debit (Work)", 380f, 194f, textPaint)
                canvas.drawText("Credit (Paid)", 470f, 194f, textPaint)

                // Divider line below header
                paint.color = Color.DKGRAY
                paint.strokeWidth = 1f
                canvas.drawLine(40f, 200f, 555f, 200f, paint)
            }

            drawPageHeader(canvas, pageNumber)

            var currentY = 215f
            val itemHeight = 24f
            val bottomMargin = 780f

            if (sortedLogs.isEmpty()) {
                textPaint.color = Color.GRAY
                textPaint.textSize = 11f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                canvas.drawText("No work or payment entries found for this farmer.", 50f, currentY, textPaint)
            } else {
                sortedLogs.forEachIndexed { index, log ->
                    if (currentY + itemHeight > bottomMargin) {
                        // Draw Footer
                        textPaint.color = Color.GRAY
                        textPaint.textSize = 9f
                        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                        canvas.drawText("Page $pageNumber", 500f, 810f, textPaint)

                        pdfDocument.finishPage(page)

                        pageNumber++
                        pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                        page = pdfDocument.startPage(pageInfo)
                        canvas = page.canvas

                        drawPageHeader(canvas, pageNumber)
                        currentY = 215f
                    }

                    // Row background
                    if (index % 2 == 1) {
                        paint.color = Color.rgb(248, 248, 250)
                        canvas.drawRect(40f, currentY - 14f, 555f, currentY + 8f, paint)
                    }

                    textPaint.color = Color.BLACK
                    textPaint.textSize = 10f
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

                    if (log.first == "WORK") {
                        val w = works.find { it.date == log.second }
                        if (w != null) {
                            // Date
                            canvas.drawText(formatDate(w.date), 50f, currentY, textPaint)
                            // Description
                            val desc = "Work: ${w.workType} (${String.format(Locale.getDefault(), "%.1f", w.area)} Bigha)"
                            val descText = if (desc.length > 35) desc.substring(0, 32) + "..." else desc
                            canvas.drawText(descText, 140f, currentY, textPaint)
                            // Debit (Work amount)
                            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            canvas.drawText("₹${formatCurrency(w.amount)}", 380f, currentY, textPaint)
                            // Credit (empty for work)
                            canvas.drawText("-", 470f, currentY, textPaint)
                        }
                    } else {
                        val p = payments.find { it.date == log.second }
                        if (p != null) {
                            // Date
                            canvas.drawText(formatDate(p.date), 50f, currentY, textPaint)
                            // Description
                            val desc = "Payment: ${p.paymentMethod}"
                            canvas.drawText(desc, 140f, currentY, textPaint)
                            // Debit (empty for payment)
                            canvas.drawText("-", 380f, currentY, textPaint)
                            // Credit (Paid amount)
                            textPaint.color = Color.rgb(46, 125, 50) // Green
                            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            canvas.drawText("₹${formatCurrency(p.amount)}", 470f, currentY, textPaint)
                        }
                    }

                    currentY += itemHeight
                }
            }

            // Draw final footer
            textPaint.color = Color.GRAY
            textPaint.textSize = 9f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Page $pageNumber", 500f, 810f, textPaint)

            pdfDocument.finishPage(page)

            // Save PDF
            val nameClean = farmer.farmer.name.replace("\\s+".toRegex(), "_")
            val file = File(context.cacheDir, "${nameClean}_Statement_${System.currentTimeMillis()}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            pdfDocument.close()
            outputStream.close()

            // Share PDF
            sharePdfFile(context, file, "${farmer.farmer.name} Statement")

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error generating PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun exportIncomeExpensesPdf(
        context: Context,
        startDate: Long?,
        endDate: Long?,
        works: List<WorkEntry>,
        payments: List<Payment>,
        expenses: List<Expense>
    ) {
        val totalBilled = works.sumOf { it.amount }
        val totalReceived = payments.sumOf { it.amount }
        val totalExpenses = expenses.sumOf { it.amount }
        val netCashFlow = totalReceived - totalExpenses

        val sortedList = (
            works.map { Triple("Work: ${it.workType}", it.date, it.amount) } +
            payments.map { Triple("Collection: ${it.paymentMethod}", it.date, it.amount) } +
            expenses.map { Triple("Expense: ${it.category}", it.date, -it.amount) }
        ).sortedBy { it.second }

        try {
            val pdfDocument = PdfDocument()
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            val paint = Paint()
            val textPaint = Paint().apply {
                isAntiAlias = true
                textSize = 10f
                color = Color.BLACK
            }

            fun drawPageHeader(canvas: Canvas, pageNum: Int) {
                // Header Background bar - Forest Green
                paint.color = Color.rgb(46, 125, 50)
                canvas.drawRect(40f, 40f, 555f, 75f, paint)

                textPaint.color = Color.WHITE
                textPaint.textSize = 14f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("INCOME & EXPENSES SUMMARY REPORT", 55f, 63f, textPaint)

                textPaint.color = Color.GRAY
                textPaint.textSize = 9f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                canvas.drawText("Generated on: ${formatDate(System.currentTimeMillis())}", 40f, 95f, textPaint)

                if (startDate != null && endDate != null) {
                    textPaint.color = Color.rgb(46, 125, 50)
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    canvas.drawText("Period: ${formatDate(startDate)} - ${formatDate(endDate)}", 350f, 95f, textPaint)
                } else {
                    textPaint.color = Color.rgb(46, 125, 50)
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    canvas.drawText("Period: All Time", 350f, 95f, textPaint)
                }

                // Financial Overview boxes
                paint.color = Color.rgb(240, 244, 240)
                canvas.drawRect(40f, 105f, 555f, 165f, paint)

                textPaint.color = Color.BLACK
                textPaint.textSize = 10f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Total Billed: ₹${formatCurrency(totalBilled)}", 50f, 125f, textPaint)
                textPaint.color = Color.rgb(46, 125, 50) // Green
                canvas.drawText("Total Collected: ₹${formatCurrency(totalReceived)}", 50f, 145f, textPaint)

                textPaint.color = Color.rgb(198, 40, 40) // Red
                canvas.drawText("Total Expenses: ₹${formatCurrency(totalExpenses)}", 300f, 125f, textPaint)
                
                if (netCashFlow >= 0) {
                    textPaint.color = Color.rgb(46, 125, 50) // Green
                    canvas.drawText("Net Cash Flow: +₹${formatCurrency(netCashFlow)}", 300f, 145f, textPaint)
                } else {
                    textPaint.color = Color.rgb(198, 40, 40) // Red
                    canvas.drawText("Net Cash Flow: -₹${formatCurrency(Math.abs(netCashFlow))}", 300f, 145f, textPaint)
                }

                // Table Header
                paint.color = Color.rgb(230, 240, 230)
                canvas.drawRect(40f, 180f, 555f, 200f, paint)

                textPaint.color = Color.BLACK
                textPaint.textSize = 10f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Date", 50f, 194f, textPaint)
                canvas.drawText("Description", 140f, 194f, textPaint)
                canvas.drawText("Type", 360f, 194f, textPaint)
                canvas.drawText("Amount", 460f, 194f, textPaint)

                paint.color = Color.DKGRAY
                paint.strokeWidth = 1f
                canvas.drawLine(40f, 200f, 555f, 200f, paint)
            }

            drawPageHeader(canvas, pageNumber)

            var currentY = 215f
            val itemHeight = 24f
            val bottomMargin = 780f

            if (sortedList.isEmpty()) {
                textPaint.color = Color.GRAY
                textPaint.textSize = 11f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                canvas.drawText("No financial transactions found for the specified period.", 50f, currentY, textPaint)
            } else {
                sortedList.forEachIndexed { index, triple ->
                    if (currentY + itemHeight > bottomMargin) {
                        textPaint.color = Color.GRAY
                        textPaint.textSize = 9f
                        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                        canvas.drawText("Page $pageNumber", 500f, 810f, textPaint)

                        pdfDocument.finishPage(page)

                        pageNumber++
                        pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                        page = pdfDocument.startPage(pageInfo)
                        canvas = page.canvas

                        drawPageHeader(canvas, pageNumber)
                        currentY = 215f
                    }

                    if (index % 2 == 1) {
                        paint.color = Color.rgb(245, 245, 245)
                        canvas.drawRect(40f, currentY - 14f, 555f, currentY + 8f, paint)
                    }

                    textPaint.color = Color.BLACK
                    textPaint.textSize = 10f
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

                    // Date
                    canvas.drawText(formatDate(triple.second), 50f, currentY, textPaint)

                    // Description
                    val desc = triple.first
                    val descText = if (desc.length > 30) desc.substring(0, 27) + "..." else desc
                    canvas.drawText(descText, 140f, currentY, textPaint)

                    // Type
                    val typeText = when {
                        desc.startsWith("Work:") -> "Work (Billed)"
                        desc.startsWith("Collection:") -> "Received"
                        else -> "Expense"
                    }
                    canvas.drawText(typeText, 360f, currentY, textPaint)

                    // Amount with color
                    val amt = triple.third
                    if (amt >= 0) {
                        textPaint.color = Color.rgb(46, 125, 50) // Green
                        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        canvas.drawText("+₹${formatCurrency(amt)}", 460f, currentY, textPaint)
                    } else {
                        textPaint.color = Color.rgb(198, 40, 40) // Red
                        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        canvas.drawText("-₹${formatCurrency(Math.abs(amt))}", 460f, currentY, textPaint)
                    }

                    currentY += itemHeight
                }
            }

            textPaint.color = Color.GRAY
            textPaint.textSize = 9f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Page $pageNumber", 500f, 810f, textPaint)

            pdfDocument.finishPage(page)

            val file = File(context.cacheDir, "Income_Expenses_${System.currentTimeMillis()}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            pdfDocument.close()
            outputStream.close()

            sharePdfFile(context, file, "Income & Expenses Report")
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error exporting PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun sharePdfFile(context: Context, file: File, title: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri: Uri = FileProvider.getUriForFile(context, authority, file)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Share Report via"))
    }
}
