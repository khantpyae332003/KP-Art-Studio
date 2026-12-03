package com.kp.artstudio;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.InputType;
import android.view.WindowInsets;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public final class QuickActivity extends Activity {
    private static final int SELECT = 1, DESTINATION = 2, MAX_IMAGES = 32, SAVE_PDF = 3, SELECT_PDF = 4, SAVE_PDF_PAGE = 5;
    private final ArrayList<Uri> sources = new ArrayList<>();
    private static final String[] MIMES = {"image/png", "image/jpeg", "image/webp"};
    private static final String[] SUFFIXES = {".png", ".jpg", ".webp"};
    private Button choose, begin, cancel, makePdf, openPdf;
    private Uri pdf;
    private int pdfPage = 1;
    private Spinner format, processing;
    private TextView progress, results;
    private EditText edge, quality;
    private volatile boolean stopped;
    private boolean busy;
    private int requestedEdge, requestedQuality, requestedFormat, requestedProcessing;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff121a26);
        int padding = Math.round(16 * getResources().getDisplayMetrics().density);
        root.setPadding(padding, padding, padding, padding);
        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                root.setPadding(padding + safe.left, padding + safe.top,
                        padding + safe.right, padding + safe.bottom);
                return insets;
            });
        }
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
        scroll.requestApplyInsets();

        TextView title = text(root, R.string.quick_tools);
        title.setTextSize(23);
        choose = button(root, R.string.batch_select, this::chooseSources);
        format = new Spinner(this);
        format.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{getString(R.string.png), getString(R.string.jpeg), getString(R.string.webp)}));
        root.addView(format);
        processing = new Spinner(this);
        processing.setContentDescription(getText(R.string.offline_process));
        processing.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{getString(R.string.offline_none),getString(R.string.offline_enhance),
                        getString(R.string.offline_denoise),getString(R.string.offline_upscale)}));
        root.addView(processing);
        edge = number(root, R.string.batch_edge, ProjectStore.MAX_EDGE);
        quality = number(root, R.string.output_quality, 95);
        begin = button(root, R.string.batch_folder, this::chooseFolder);
        makePdf = button(root, R.string.images_to_pdf, () -> {
            if (sources.size() > PdfTools.MAX_IMAGES) {
                progress.setText(R.string.pdf_limit);
                return;
            }
            pickPdfOutput(false);
        });
        openPdf = button(root, R.string.pdf_to_png, () -> startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/pdf")
                        .addCategory(Intent.CATEGORY_OPENABLE), SELECT_PDF));
        cancel = button(root, R.string.cancel, () -> stopped = true);
        progress = text(root, 0);
        results = text(root, 0);
        if (state != null) {
            ArrayList<String> previous = state.getStringArrayList("sources");
            if (previous != null) for (String value : previous) sources.add(Uri.parse(value));
            requestedEdge = state.getInt("edge", ProjectStore.MAX_EDGE);
            requestedQuality = state.getInt("quality", 95);
            requestedFormat = state.getInt("format");
            requestedProcessing = state.getInt("processing");
            processing.setSelection(requestedProcessing);
            format.setSelection(requestedFormat);
            edge.setText(getString(R.string.numeric_value, requestedEdge));
            quality.setText(getString(R.string.numeric_value, requestedQuality));
            String document = state.getString("pdf");
            if (document != null) pdf = Uri.parse(document);
            pdfPage = state.getInt("pdfPage", 1);
        }
        updateControls();
    }

    private Button button(LinearLayout root, int label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        root.addView(button);
        return button;
    }

    private TextView text(LinearLayout parent, int label) {
        TextView text = new TextView(this);
        if (label != 0) text.setText(label);
        parent.addView(text);
        return text;
    }

    private EditText number(LinearLayout root, int label, int initial) {
        text(root, label);
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(getString(R.string.numeric_value, initial));
        input.setContentDescription(getText(label));
        root.addView(input);
        return input;
    }

    private void chooseSources() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, SELECT);
    }

    private void chooseFolder() {
        try {
            requestedEdge = Integer.parseInt(edge.getText().toString());
            requestedQuality = Integer.parseInt(quality.getText().toString());
            requestedFormat = format.getSelectedItemPosition();
            requestedProcessing = processing.getSelectedItemPosition();
            if (requestedProcessing != OfflineImage.NONE && requestedEdge > OfflineImage.MAX_EDGE) {
                progress.setText(R.string.offline_limit); return;
            }
            if (requestedEdge < 1 || requestedEdge > ProjectStore.MAX_EDGE
                    || requestedQuality < 1 || requestedQuality > 100) throw new NumberFormatException();
        } catch (NumberFormatException error) {
            progress.setText(R.string.invalid_output);
            return;
        }
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), DESTINATION);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || busy) return;
        if (request == SELECT) {
            android.content.ClipData clips = data.getClipData();
            if (clips != null && clips.getItemCount() > MAX_IMAGES) {
                progress.setText(R.string.batch_limit);
                return;
            }
            sources.clear();
            if (clips != null) {
                for (int i = 0; i < clips.getItemCount(); i++) {
                    Uri uri = clips.getItemAt(i).getUri();
                    if (uri != null && !sources.contains(uri)) sources.add(uri);
                }
            } else if (data.getData() != null) {
                sources.add(data.getData());
            }
            progress.setText(getString(R.string.batch_selected, sources.size()));
            results.setText("");
            updateControls();
        } else if (request == SELECT_PDF && data.getData() != null) {
            pdf = data.getData();
            askPdfPage();
        } else if (request == SAVE_PDF && data.getData() != null && !sources.isEmpty()) {
            processPdf(data.getData(), false);
        } else if (request == SAVE_PDF_PAGE && data.getData() != null && pdf != null) {
            processPdf(data.getData(), true);
        } else if (request == DESTINATION && data.getData() != null && !sources.isEmpty()) {
            runBatch(data.getData());
        }
    }

    private void updateControls() {
        choose.setEnabled(!busy);
        format.setEnabled(!busy);
        processing.setEnabled(!busy);
        edge.setEnabled(!busy);
        quality.setEnabled(!busy);
        begin.setEnabled(!busy && !sources.isEmpty());
        makePdf.setEnabled(!busy && !sources.isEmpty());
        openPdf.setEnabled(!busy);
        cancel.setEnabled(busy);
    }

    private void askPdfPage() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText("1");
        input.setContentDescription(getText(R.string.pdf_page));
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.pdf_page).setView(input)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.apply, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    try {
                        pdfPage = Integer.parseInt(input.getText().toString());
                        if (pdfPage < 1) throw new NumberFormatException();
                        dialog.dismiss();
                        pickPdfOutput(true);
                    } catch (NumberFormatException error) {
                        input.setError(getText(R.string.pdf_invalid_page));
                    }
                }));
        dialog.show();
    }

    private void pickPdfOutput(boolean image) {
        Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(image ? "image/png" : "application/pdf")
                .putExtra(Intent.EXTRA_TITLE, image ? "KP-Page-" + pdfPage + ".png" : "KP-Images.pdf");
        startActivityForResult(picker, image ? SAVE_PDF_PAGE : SAVE_PDF);
    }

    private void processPdf(Uri destination, boolean renderPage) {
        List<Uri> items = renderPage ? java.util.Collections.singletonList(pdf) : new ArrayList<>(sources);
        int page = pdfPage;
        stopped = false;
        busy = true;
        progress.setText(R.string.working);
        results.setText("");
        updateControls();
        new Thread(() -> {
            List<File> inputs = new ArrayList<>();
            File output = null;
            boolean sent = false;
            try {
                for (Uri uri : items) {
                    File input = File.createTempFile("pdf-input-", ".tmp", getCacheDir());
                    inputs.add(input);
                    copyInput(uri, input);
                    if (stopped) throw new IOException("Canceled");
                }
                output = File.createTempFile("pdf-output-", ".tmp", getCacheDir());
                if (renderPage) PdfTools.renderPage(inputs.get(0), page, output);
                else PdfTools.write(inputs, output);
                if (stopped) throw new IOException("Canceled");
                try (OutputStream stream = getContentResolver().openOutputStream(destination, "wt")) {
                    if (stream == null) throw new IOException("Output unavailable");
                    java.nio.file.Files.copy(output.toPath(), stream);
                }
                sent = true;
            } catch (IOException | RuntimeException | OutOfMemoryError error) {
                android.util.Log.w("KPPdf", "Processing failed: " + error.getClass().getSimpleName());
            } finally {
                for (File input : inputs) input.delete();
                if (output != null) output.delete();
                if (!sent) {
                    try {
                        DocumentsContract.deleteDocument(getContentResolver(), destination);
                    } catch (IOException | RuntimeException ignored) {
                        // Some document providers cannot delete an unfinished file.
                    }
                }
            }
            boolean success = sent;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                busy = false;
                updateControls();
                progress.setText(success ? R.string.pdf_saved : R.string.pdf_failed);
            });
        }, "kp-pdf-export").start();
    }

    private void runBatch(Uri tree) {
        Uri folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        List<Uri> items = new ArrayList<>(sources);
        int index = requestedFormat, maxEdge = requestedEdge, compression = requestedQuality,
                operation = requestedProcessing;
        long job = System.currentTimeMillis();
        busy = true;
        stopped = false;
        results.setText("");
        updateControls();
        new Thread(() -> {
            int success = 0, failure = 0;
            for (int i = 0; i < items.size() && !stopped; i++) {
                int number = i + 1;
                File input = null, encoded = null;
                Uri published = null;
                boolean written = false;
                try {
                    input = File.createTempFile("quick-input-", ".image", getCacheDir());
                    encoded = File.createTempFile("quick-output-", ".image", getCacheDir());
                    copyInput(items.get(i), input);
                    if (stopped) break;
                    QuickImage.encode(input, encoded, MIMES[index], maxEdge, compression, operation, () -> stopped);
                    if (stopped) break;
                    published = DocumentsContract.createDocument(getContentResolver(), folder, MIMES[index],
                            "KP-" + job + "-" + number + SUFFIXES[index]);
                    if (published == null) throw new IOException("Output document not created");
                    try (OutputStream output = getContentResolver().openOutputStream(published, "wt")) {
                        if (output == null) throw new IOException("Output document not available");
                        java.nio.file.Files.copy(encoded.toPath(), output);
                    }
                    success++;
                    written = true;
                } catch (IOException | RuntimeException | OutOfMemoryError error) {
                    failure++;
                } finally {
                    if (input != null) input.delete();
                    if (encoded != null) encoded.delete();
                    if (published != null && !written) {
                        try {
                            DocumentsContract.deleteDocument(getContentResolver(), published);
                        } catch (IOException | RuntimeException ignored) {
                            // The provider can reject deletion of an incomplete output.
                        }
                    }
                }
                boolean wroteItem = written;
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    progress.setText(getString(R.string.batch_progress, number, items.size()));
                    results.append(getString(wroteItem ? R.string.batch_item_ok : R.string.batch_item_fail, number));
                    results.append("\n");
                });
            }
            int completed = success, errors = failure;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                busy = false;
                updateControls();
                progress.setText(getString(stopped ? R.string.batch_cancelled : R.string.batch_done, completed, errors));
            });
        }, "kp-batch-export").start();
    }

    private void copyInput(Uri uri, File destination) throws IOException {
        try (InputStream input = getContentResolver().openInputStream(uri);
             OutputStream output = new java.io.FileOutputStream(destination)) {
            if (input == null) throw new IOException("Input unavailable");
            byte[] buffer = new byte[32768];
            long size = 0;
            int count;
            while (!stopped && (count = input.read(buffer)) != -1) {
                size += count;
                if (size > ProjectStore.MAX_ASSET_BYTES) throw new IOException("Input too large");
                output.write(buffer, 0, count);
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        ArrayList<String> saved = new ArrayList<>();
        for (Uri uri : sources) saved.add(uri.toString());
        state.putStringArrayList("sources", saved);
        state.putInt("edge", requestedEdge);
        state.putInt("quality", requestedQuality);
        state.putInt("format", requestedFormat);
        state.putInt("processing", requestedProcessing);
        if (pdf != null) state.putString("pdf", pdf.toString());
        state.putInt("pdfPage", pdfPage);
    }

    @Override protected void onDestroy() {
        stopped = true;
        super.onDestroy();
    }
}
