package utils;

import javax.swing.table.TableModel;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Utility class for exporting JTable models and report rows to RFC-4180 compliant CSV files.
 */
public final class CSVExporter {
    private CSVExporter() {
    }

    /**
     * Exports any Swing TableModel (headers + all rows) to the target CSV file.
     *
     * @param model      table model containing columns and rows
     * @param targetFile destination .csv file
     * @throws IOException if writing fails
     */
    public static void exportTableModel(TableModel model, File targetFile) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(targetFile), StandardCharsets.UTF_8))) {

            // Write UTF-8 BOM so Excel opens special symbols cleanly
            writer.write('\uFEFF');

            int cols = model.getColumnCount();
            for (int c = 0; c < cols; c++) {
                if (c > 0) writer.write(',');
                writer.write(escapeCsv(model.getColumnName(c)));
            }
            writer.newLine();

            int rows = model.getRowCount();
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    if (c > 0) writer.write(',');
                    Object val = model.getValueAt(r, c);
                    writer.write(escapeCsv(val != null ? val.toString() : ""));
                }
                writer.newLine();
            }
        }
    }

    /**
     * Exports raw header + string rows to CSV.
     */
    public static void exportRows(String[] headers, List<String[]> rows, File targetFile) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(targetFile), StandardCharsets.UTF_8))) {
            writer.write('\uFEFF');

            for (int c = 0; c < headers.length; c++) {
                if (c > 0) writer.write(',');
                writer.write(escapeCsv(headers[c]));
            }
            writer.newLine();

            for (String[] row : rows) {
                for (int c = 0; c < headers.length; c++) {
                    if (c > 0) writer.write(',');
                    String cell = c < row.length && row[c] != null ? row[c] : "";
                    writer.write(escapeCsv(cell));
                }
                writer.newLine();
            }
        }
    }

    private static String escapeCsv(String value) {
        if (value == null) return "";
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }
}
