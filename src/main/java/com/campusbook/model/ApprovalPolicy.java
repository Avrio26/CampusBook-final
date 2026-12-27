package com.campusbook.model;

/**
 * Kontrak aturan persetujuan peminjaman fasilitas pada CampusBook.
 * Sesuai Final Class Diagram (Tabel 5 &amp; Tabel 6):
 * {@code ApprovalPolicy <<interface>>} dengan method {@code canApprove(Booking) : boolean},
 * diimplementasikan oleh {@link Admin}.
 */
public interface ApprovalPolicy {

    /**
     * Memeriksa apakah suatu pengajuan peminjaman memenuhi syarat dasar untuk disetujui.
     *
     * @param booking objek peminjaman yang akan dievaluasi
     * @return {@code true} jika peminjaman layak diproses untuk persetujuan, {@code false} jika tidak
     */
    boolean canApprove(Booking booking);
}
