
package com.example.Billing_System.Services;

import com.example.Billing_System.Models.*;
import com.example.Billing_System.Repository.*;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.properties.TextAlignment;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.data.category.DefaultCategoryDataset;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class PdfEmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private  BillingService billingService;

    @Autowired
    private BillItemRepository billItemRepository;

    // Generate PDF for a single bill
    public byte[] generateBillPdf(Long billId) throws Exception {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> new RuntimeException("Bill not found"));

        List<BillItem> billItems = billItemRepository.findByBill(bill);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfDocument pdfDoc = new PdfDocument(new PdfWriter(baos));
        Document document = new Document(pdfDoc);

        // Header
        document.add(new Paragraph("INVOICE")
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(20)
                .setBold());

        document.add(new Paragraph("\n"));

        // Bill details
        document.add(new Paragraph("Bill Number: " + bill.getBillNumber()));
        document.add(new Paragraph("Date: " + bill.getBillDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
        document.add(new Paragraph("Customer: " + bill.getCustomer().getName()));
        document.add(new Paragraph("Email: " + bill.getCustomer().getEmail()));
        document.add(new Paragraph("Cashier: " + bill.getCashier().getName()));

        document.add(new Paragraph("\n"));

        // Items table
        Table table = new Table(5);
        table.addHeaderCell(new Cell().add(new Paragraph("Item").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Quantity").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Unit Price").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Discount").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Total").setBold()));

        for (BillItem item : billItems) {
            table.addCell(item.getItem().getName());
            table.addCell(item.getQuantity().toString());
            table.addCell("$" + item.getUnitPrice().toString());
            table.addCell("$" + (item.getItemDiscount() != null ? item.getItemDiscount().toString() : "0.00"));
            table.addCell("$" + item.getTotalPrice().toString());
        }

        document.add(table);

        document.add(new Paragraph("\n"));

        // Totals
        document.add(new Paragraph("Subtotal: $" + bill.getTotalAmount().toString()).setTextAlignment(TextAlignment.RIGHT));
        document.add(new Paragraph("Total Discount: $" + bill.getDiscountAmount().toString()).setTextAlignment(TextAlignment.RIGHT));
        document.add(new Paragraph("Final Amount: $" + bill.getFinalAmount().toString())
                .setTextAlignment(TextAlignment.RIGHT)
                .setBold()
                .setFontSize(14));

        document.close();
        return baos.toByteArray();
    }

    // Generate PDF for bill history (for admin/cashier)
    public byte[] generateBillHistoryPdf(List<Bill> bills) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfDocument pdfDoc = new PdfDocument(new PdfWriter(baos));
        Document document = new Document(pdfDoc);

        // Header
        document.add(new Paragraph("BILL HISTORY REPORT")
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(20)
                .setBold());

        document.add(new Paragraph("Generated on: " + java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .setTextAlignment(TextAlignment.CENTER));

        document.add(new Paragraph("\n"));

        // Summary
        BigDecimal totalRevenue = bills.stream()
                .map(Bill::getFinalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        document.add(new Paragraph("Total Bills: " + bills.size()));
        document.add(new Paragraph("Total Revenue: $" + totalRevenue.toString()).setBold());

        document.add(new Paragraph("\n"));

        // Bills table
        Table table = new Table(6);
        table.addHeaderCell(new Cell().add(new Paragraph("Bill #").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Date").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Customer").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Cashier").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Discount").setBold()));
        table.addHeaderCell(new Cell().add(new Paragraph("Final Amount").setBold()));

        for (Bill bill : bills) {
            table.addCell(bill.getBillNumber());
            table.addCell(bill.getBillDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
            table.addCell(bill.getCustomer().getName());
            table.addCell(bill.getCashier().getName());
            table.addCell("$" + bill.getDiscountAmount().toString());
            table.addCell("$" + bill.getFinalAmount().toString());
        }

        document.add(table);
        document.close();
        return baos.toByteArray();
    }

    // Send bill via email
    public String sendBillEmail(Long billId) {
        try {
            Bill bill = billRepository.findById(billId)
                    .orElseThrow(() -> new RuntimeException("Bill not found"));

            byte[] pdfData = generateBillPdf(billId);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);

            helper.setTo(bill.getCustomer().getEmail());
            helper.setSubject("Your Invoice - " + bill.getBillNumber());
            helper.setText("Dear " + bill.getCustomer().getName() + ",\n\n" +
                    "Please find your invoice attached.\n\n" +
                    "Bill Number: " + bill.getBillNumber() + "\n" +
                    "Amount: $" + bill.getFinalAmount() + "\n\n" +
                    "Thank you for your business!\n\n" +
                    "Best regards,\nYour Store");

            helper.addAttachment("Invoice_" + bill.getBillNumber() + ".pdf",
                    new ByteArrayResource(pdfData));

            mailSender.send(message);
            return "Email sent successfully to " + bill.getCustomer().getEmail();

        } catch (Exception e) {
            return "Failed to send email: " + e.getMessage();
        }
    }

    public String sendRegistrationEmail(String customerName, String customerEmail) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);

            helper.setTo(customerEmail);
            helper.setSubject("Registration Successful - Welcome!");
            helper.setText("Dear " + customerName + ",\n\n" +
                    "Congratulations! Your account has been successfully registered in our billing system.\n\n" +
                    "You can now make purchases and receive invoices at this email address.\n\n" +
                    "Thank you for choosing our store!\n\n" +
                    "Best regards,\n" +
                    "Store Management Team");

            mailSender.send(message);
            return "Registration email sent successfully";

        } catch (Exception e) {
            return "Failed to send registration email: " + e.getMessage();
        }
    }



    // Generate PDF for monthly report with embedded bar chart
    public byte[] generateMonthlyReportPdfWithChart(int month, int year) throws Exception {
        // Get report data from billing service
        Map<String, Object> reportData = billingService.getMonthlyReportData(month, year);
        Map<String, BigDecimal> weeklyRevenue = (Map<String, BigDecimal>) reportData.get("weeklyRevenue");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfDocument pdfDoc = new PdfDocument(new PdfWriter(baos));
        Document document = new Document(pdfDoc);

        // Header
        document.add(new Paragraph("MONTHLY SALES REPORT")
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(24)
                .setBold());

        document.add(new Paragraph(reportData.get("monthName") + " " + year)
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(16));

        document.add(new Paragraph("Generated on: " + java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .setTextAlignment(TextAlignment.CENTER));

        document.add(new Paragraph("\n"));

        // Summary Section
        document.add(new Paragraph("MONTHLY SUMMARY").setBold().setFontSize(16));
        document.add(new Paragraph("Total Bills: " + reportData.get("totalBills")));
        document.add(new Paragraph("Total Revenue: $" + reportData.get("totalRevenue").toString()).setBold());
        document.add(new Paragraph("Unique Customers: " + reportData.get("uniqueCustomers")));

        document.add(new Paragraph("\n"));

        // Generate and embed bar chart
        byte[] chartImage = generateWeeklyRevenueChart(weeklyRevenue, (String) reportData.get("monthName"), year);

        // Add chart to PDF
        com.itextpdf.layout.element.Image chart = new com.itextpdf.layout.element.Image(
                com.itextpdf.io.image.ImageDataFactory.create(chartImage));
        chart.setWidth(500);
        chart.setHeight(300);
        chart.setHorizontalAlignment(com.itextpdf.layout.properties.HorizontalAlignment.CENTER);

        document.add(new Paragraph("WEEKLY REVENUE CHART").setBold().setFontSize(16));
        document.add(chart);

        document.add(new Paragraph("\n"));

        // Weekly breakdown table
        document.add(new Paragraph("WEEKLY BREAKDOWN").setBold().setFontSize(16));

        Table weeklyTable = new Table(2);
        weeklyTable.addHeaderCell(new Cell().add(new Paragraph("Week").setBold()));
        weeklyTable.addHeaderCell(new Cell().add(new Paragraph("Revenue").setBold()));

        for (Map.Entry<String, BigDecimal> entry : weeklyRevenue.entrySet()) {
            weeklyTable.addCell(entry.getKey());
            weeklyTable.addCell("$" + entry.getValue().toString());
        }

        document.add(weeklyTable);

        document.close();
        return baos.toByteArray();
    }

    // Generate bar chart as byte array
    private byte[] generateWeeklyRevenueChart(Map<String, BigDecimal> weeklyRevenue, String monthName, int year) throws Exception {
        // Create dataset
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();

        for (Map.Entry<String, BigDecimal> entry : weeklyRevenue.entrySet()) {
            dataset.addValue(entry.getValue().doubleValue(), "Revenue", entry.getKey());
        }

        // Create chart
        JFreeChart chart = ChartFactory.createBarChart(
                "Weekly Revenue - " + monthName + " " + year,
                "Week",
                "Revenue ($)",
                dataset
        );

        // Customize chart appearance
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainGridlinePaint(Color.LIGHT_GRAY);
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setSeriesPaint(0, new Color(59, 130, 246)); // Blue color
        renderer.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter());

        // Convert chart to image bytes
        BufferedImage chartImage = chart.createBufferedImage(800, 400);
        ByteArrayOutputStream chartBaos = new ByteArrayOutputStream();
        ImageIO.write(chartImage, "PNG", chartBaos);

        return chartBaos.toByteArray();
    }

    // Generate PDF for daily report with embedded bar chart
    public byte[] generateDailyReportPdfWithChart(int month, int year) throws Exception {
        // Get report data from billing service
        Map<String, Object> reportData = billingService.getDailyReportData(month, year);
        Map<String, BigDecimal> dailyRevenue = (Map<String, BigDecimal>) reportData.get("dailyRevenue");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfDocument pdfDoc = new PdfDocument(new PdfWriter(baos));
        Document document = new Document(pdfDoc);

        // Header
        document.add(new Paragraph("DAILY SALES REPORT")
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(24)
                .setBold());

        document.add(new Paragraph(reportData.get("monthName") + " " + year)
                .setTextAlignment(TextAlignment.CENTER)
                .setFontSize(16));

        document.add(new Paragraph("Generated on: " + java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .setTextAlignment(TextAlignment.CENTER));

        document.add(new Paragraph("\n"));

        // Summary Section
        document.add(new Paragraph("MONTHLY SUMMARY").setBold().setFontSize(16));
        document.add(new Paragraph("Total Bills: " + reportData.get("totalBills")));
        document.add(new Paragraph("Total Revenue: $" + reportData.get("totalRevenue").toString()).setBold());
        document.add(new Paragraph("Unique Customers: " + reportData.get("uniqueCustomers")));

        document.add(new Paragraph("\n"));

        // Generate and embed bar chart
        byte[] chartImage = generateDailyRevenueChart(dailyRevenue, (String) reportData.get("monthName"), year);

        // Add chart to PDF
        com.itextpdf.layout.element.Image chart = new com.itextpdf.layout.element.Image(
                com.itextpdf.io.image.ImageDataFactory.create(chartImage));
        chart.setWidth(500);
        chart.setHeight(300);
        chart.setHorizontalAlignment(com.itextpdf.layout.properties.HorizontalAlignment.CENTER);

        document.add(new Paragraph("DAILY REVENUE CHART").setBold().setFontSize(16));
        document.add(chart);

        document.add(new Paragraph("\n"));

        // Daily breakdown table (show only days with revenue > 0 to save space)
        document.add(new Paragraph("DAILY BREAKDOWN (Days with Sales)").setBold().setFontSize(16));

        Table dailyTable = new Table(2);
        dailyTable.addHeaderCell(new Cell().add(new Paragraph("Day").setBold()));
        dailyTable.addHeaderCell(new Cell().add(new Paragraph("Revenue").setBold()));

        for (Map.Entry<String, BigDecimal> entry : dailyRevenue.entrySet()) {
            if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) { // Only show days with sales
                dailyTable.addCell("Day " + entry.getKey());
                dailyTable.addCell("$" + entry.getValue().toString());
            }
        }

        document.add(dailyTable);

        document.close();
        return baos.toByteArray();
    }

    // Generate bar chart as byte array for daily revenue
    private byte[] generateDailyRevenueChart(Map<String, BigDecimal> dailyRevenue, String monthName, int year) throws Exception {
        // Create dataset
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();

        for (Map.Entry<String, BigDecimal> entry : dailyRevenue.entrySet()) {
            dataset.addValue(entry.getValue().doubleValue(), "Revenue", entry.getKey());
        }

        // Create chart
        JFreeChart chart = ChartFactory.createBarChart(
                "Daily Revenue - " + monthName + " " + year,
                "Day of Month",
                "Revenue ($)",
                dataset
        );

        // Customize chart appearance
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainGridlinePaint(Color.LIGHT_GRAY);
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setSeriesPaint(0, new Color(255, 165, 0)); // Orange color to differentiate from weekly
        renderer.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter());

        // Convert chart to image bytes
        BufferedImage chartImage = chart.createBufferedImage(1000, 400); // Made wider for more days
        ByteArrayOutputStream chartBaos = new ByteArrayOutputStream();
        ImageIO.write(chartImage, "PNG", chartBaos);

        return chartBaos.toByteArray();
    }

}