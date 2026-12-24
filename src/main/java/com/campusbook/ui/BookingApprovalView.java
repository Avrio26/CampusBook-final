package com.campusbook.ui;

import com.campusbook.model.Admin;
import com.campusbook.model.Booking;
import com.campusbook.model.BookingStatus;
import com.campusbook.model.Facility;
import com.campusbook.service.BookingService;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Tampilan pendukung untuk admin dalam memproses pengajuan peminjaman.
 *
 * Logika persetujuan dan penolakan tetap didelegasikan ke BookingService.
 */
public class BookingApprovalView extends VBox {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final BookingService bookingService;
    private final Admin admin;
    private final Runnable onBack;

    private final ListView<Booking> bookingListView =
            new ListView<>();

    private final Label feedbackLabel =
            new Label();

    public BookingApprovalView(
            BookingService bookingService,
            Admin admin,
            Runnable onBack) {

        if (bookingService == null) {
            throw new IllegalArgumentException(
                    "BookingService tidak boleh null."
            );
        }

        if (admin == null) {
            throw new IllegalArgumentException(
                    "Admin tidak boleh null."
            );
        }

        this.bookingService = bookingService;
        this.admin = admin;
        this.onBack = onBack != null ? onBack : () -> {
        };

        setSpacing(16);
        setPadding(new Insets(24));
        setAlignment(Pos.TOP_LEFT);

        createView();
        loadPendingBookings();
    }

    private void createView() {
        Label title = new Label("Persetujuan Peminjaman");

        title.setStyle(
                "-fx-font-size: 20px;" +
                "-fx-font-weight: bold;"
        );

        Label adminLabel = new Label(
                "Admin: " + admin.getName()
                        + " | NIP: " + admin.getNip()
        );

        bookingListView.setPrefHeight(320);
        bookingListView.setCellFactory(
                listView -> new javafx.scene.control.ListCell<>() {
                    @Override
                    protected void updateItem(
                            Booking booking,
                            boolean empty) {

                        super.updateItem(booking, empty);

                        if (empty || booking == null) {
                            setText(null);
                            return;
                        }

                        Facility facility = booking.getFacility();

                        String facilityName =
                                facility == null
                                        ? "Fasilitas tidak diketahui"
                                        : facility.getName();

                        String start = booking.getStartTime() == null
                                ? "-"
                                : booking.getStartTime().format(DATE_FORMAT);

                        String end = booking.getEndTime() == null
                                ? "-"
                                : booking.getEndTime().format(DATE_FORMAT);

                        setText(
                                "Booking #" + booking.getId()
                                        + " | Mahasiswa ID: "
                                        + booking.getStudentId()
                                        + "\nFasilitas: " + facilityName
                                        + "\nJadwal: " + start + " - " + end
                                        + "\nStatus: " + booking.getStatus()
                        );
                    }
                }
        );

        Button refreshButton =
                new Button("Muat Ulang");

        refreshButton.setOnAction(
                event -> loadPendingBookings()
        );

        Button approveButton =
                new Button("Approve");

        approveButton.setOnAction(
                event -> handleApprove()
        );

        Button rejectButton =
                new Button("Reject");

        rejectButton.setOnAction(
                event -> handleReject()
        );

        Button backButton =
                new Button("Kembali");

        backButton.setOnAction(
                event -> onBack.run()
        );

        HBox actions = new HBox(
                10,
                refreshButton,
                approveButton,
                rejectButton,
                backButton
        );

        actions.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(
                title,
                adminLabel,
                new Label("Daftar pengajuan menunggu persetujuan:"),
                bookingListView,
                actions,
                feedbackLabel
        );
    }

    private boolean loadPendingBookings() {
        try {
                List<Booking> bookings =
                        bookingService.getPendingBookings();

                if (bookings == null) {
                bookingListView.setItems(
                        FXCollections.observableArrayList()
                );
                return false;
                }

                bookingListView.setItems(
                        FXCollections.observableArrayList(bookings)
                );

                feedbackLabel.setText(
                        bookings.isEmpty()
                                ? "Tidak ada pengajuan yang menunggu persetujuan."
                                : bookings.size()
                                        + " pengajuan menunggu persetujuan."
                );

                return true;

             } catch (RuntimeException exception) {
                feedbackLabel.setText(
                        "Gagal memuat pengajuan: "
                                + exception.getMessage()
                );
                return false;
                }
        }

    private void handleApprove() {
        Booking selected = bookingListView.getSelectionModel()
                .getSelectedItem();

        if (selected == null) {
            showWarning("Pilih pengajuan yang ingin disetujui.");
            return;
        }

        if (!admin.isLoggedIn()) {
            showWarning("Sesi admin tidak aktif. Silakan login kembali.");
            return;
        }

        boolean approved = bookingService.approveBooking(
                admin,
                selected.getId()
        );

        String actionMessage = approved
                ? "Booking #" + selected.getId() + " berhasil disetujui."
                : "Persetujuan gagal. Periksa status, jadwal bentrok, "
                        + "dan koneksi penyimpanan.";

        boolean refreshed = loadPendingBookings();

        feedbackLabel.setText(
                actionMessage
                + (refreshed ? "" : " Daftar gagal diperbarui.")
        );
    }

    private void handleReject() {
        Booking selected = bookingListView.getSelectionModel()
                .getSelectedItem();

        if (selected == null) {
            showWarning("Pilih pengajuan yang ingin ditolak.");
            return;
        }

        if (!admin.isLoggedIn()) {
            showWarning("Sesi admin tidak aktif. Silakan login kembali.");
            return;
        }

        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Tolak Pengajuan");
        dialog.setHeaderText(
                "Menolak Booking #" + selected.getId()
        );
        dialog.setContentText("Alasan penolakan:");

        Optional<String> result = dialog.showAndWait();

        if (result.isEmpty()) {
            feedbackLabel.setText(
                    "Penolakan dibatalkan."
            );
            return;
        }

        String reason = result.get().trim();

        if (reason.isBlank()) {
            showWarning("Alasan penolakan wajib diisi.");
            return;
        }

        boolean rejected = bookingService.rejectBooking(
                admin,
                selected.getId(),
                reason
        );

        String actionMessage = rejected
                ? "Booking #" + selected.getId() + " berhasil ditolak."
                : "Penolakan gagal. Periksa status dan koneksi penyimpanan.";

        boolean refreshed = loadPendingBookings();

        feedbackLabel.setText(
                actionMessage
                        + (refreshed ? "" : " Daftar gagal diperbarui.")
        );
    }

    private void showWarning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle("Peringatan");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}