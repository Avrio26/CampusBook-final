package com.campusbook.service;

import com.campusbook.model.Admin;
import com.campusbook.model.Booking;
import com.campusbook.model.BookingStatus;
import com.campusbook.model.Facility;
import com.campusbook.model.Student;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Layanan logika bisnis peminjaman dan persetujuan fasilitas kampus pada CampusBook.
 * Mengacu pada Final Class Diagram (Tabel 5 &amp; Tabel 6):
 * <ul>
 *     <li>{@code BookingService --> Booking} (dependency)</li>
 *     <li>{@code BookingService --> BookingRepository} (dependency)</li>
 * </ul>
 */
public class BookingService {
    private final BookingRepository bookingRepository;

    /**
     * Constructor default menggunakan repository lokal.
     */
    public BookingService() {
        this(new BookingRepository());
    }

    /**
     * Constructor dengan dependency injection.
     *
     * @param bookingRepository repository penyimpanan peminjaman
     */
    public BookingService(BookingRepository bookingRepository) {
        if (bookingRepository == null) {
            throw new IllegalArgumentException(
                "BookingRepository tidak boleh kosong."
            );
        }

        this.bookingRepository = bookingRepository;
    }

    /**
     * Membuat pengajuan peminjaman baru berstatus {@link BookingStatus#PENDING}
     * setelah memvalidasi data mahasiswa, fasilitas aktif, rentang waktu, dan
     * ketersediaan jadwal (tidak bentrok dengan peminjaman berstatus {@code APPROVED}).
     *
     * @param student  mahasiswa peminjam
     * @param facility fasilitas yang akan dipinjam
     * @param start    waktu mulai peminjaman
     * @param end      waktu selesai peminjaman
     * @return objek {@link Booking} yang baru dibuat dan tersimpan
     * @throws IllegalArgumentException jika input tidak valid (null, ID tidak valid, atau start &gt;= end)
     * @throws IllegalStateException    jika fasilitas tidak aktif, jadwal bentrok, atau penyimpanan gagal
     */
    public Booking createBooking(Student student, Facility facility, LocalDateTime start, LocalDateTime end) {
        if (student == null) {
            throw new IllegalArgumentException("Data mahasiswa tidak boleh kosong.");
        }

        if (student.getId() <= 0) {
            throw new IllegalArgumentException("ID mahasiswa tidak valid.");
        }
        if (!student.isLoggedIn()) {
            throw new IllegalStateException(
                "Mahasiswa harus login untuk mengajukan peminjaman."
            );
        }
        if (facility == null) {
            throw new IllegalArgumentException("Data fasilitas tidak boleh kosong.");
        }
        if (facility.getId() <= 0) {
            throw new IllegalArgumentException("ID fasilitas tidak valid.");
        }
        if (start == null || end == null) {
            throw new IllegalArgumentException("Waktu mulai dan waktu selesai wajib diisi.");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Waktu mulai harus lebih awal dari waktu selesai.");
        }
        if (!facility.isActive()) {
            throw new IllegalStateException(
                    "Fasilitas '" + facility.getName() + "' sedang tidak aktif sehingga tidak dapat dipinjam."
            );
        }
        if (!validateSchedule(facility, start, end)) {
            throw new IllegalStateException(
                    "Jadwal peminjaman bentrok dengan peminjaman lain yang sudah disetujui pada fasilitas '"
                            + facility.getName() + "'."
            );
        }

        Booking booking = new Booking(0, student.getId(), facility, start, end);
        booking.submit();
        if (!bookingRepository.save(booking)) {
            throw new IllegalStateException("Gagal menyimpan pengajuan peminjaman ke repository.");
        }
        return booking;
    }

    /**
     * Memvalidasi apakah fasilitas tersedia dan tidak bentrok dengan peminjaman
     * berstatus {@link BookingStatus#APPROVED} pada fasilitas yang sama.
     * Dua jadwal dianggap bentrok jika {@code start < endLain && end > startLain};
     * jadwal yang menempel tepat (mis. 08:00-10:00 dan 10:00-12:00) tidak dianggap bentrok.
     *
     * @param facility fasilitas yang diperiksa
     * @param start    waktu mulai yang diajukan
     * @param end      waktu selesai yang diajukan
     * @return {@code true} jika fasilitas aktif, rentang waktu valid, dan bebas bentrok
     */
    public boolean validateSchedule(Facility facility, LocalDateTime start, LocalDateTime end) {
        if (facility == null || !facility.isAvailable(start, end)) {
            return false;
        }

        List<Booking> approvedBookings = bookingRepository.findByStatus(BookingStatus.APPROVED);
        for (Booking existing : approvedBookings) {
            if (existing == null || existing.getFacility() == null) {
                continue;
            }
            if (existing.getFacility().getId() != facility.getId()) {
                continue;
            }
            if (isTimeOverlap(start, end, existing.getStartTime(), existing.getEndTime())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Menyetujui pengajuan peminjaman apabila memenuhi {@link Admin#canApprove(Booking)}
     * dan jadwalnya masih bebas bentrok terhadap peminjaman {@code APPROVED} lainnya.
     *
     * @param admin     admin pemberi persetujuan
     * @param bookingId ID peminjaman yang akan disetujui
     * @return {@code true} jika status berhasil diperbarui menjadi {@link BookingStatus#APPROVED}
     */
    public boolean approveBooking(Admin admin, int bookingId) {
        if (admin == null || bookingId <= 0) {
            return false;
        }
        Booking booking = bookingRepository.findById(bookingId);
        if (booking == null) {
            return false;
        }
        if (!admin.canApprove(booking)) {
            return false;
        }
        if (!validateSchedule(booking.getFacility(), booking.getStartTime(), booking.getEndTime())) {
            return false;
        }

        BookingStatus previousStatus = booking.getStatus();
        String previousReason = booking.getRejectionReason();
        booking.updateStatus(BookingStatus.APPROVED);
        booking.setRejectionReason("");
        boolean updated = bookingRepository.update(booking);
        if (!updated) {
            booking.updateStatus(previousStatus);
            booking.setRejectionReason(previousReason);
        }
        return updated;
    }

    /**
     * Menolak pengajuan peminjaman berstatus {@link BookingStatus#PENDING}
     * dengan alasan penolakan yang wajib diisi.
     *
     * @param admin     admin pemberi keputusan
     * @param bookingId ID peminjaman yang akan ditolak
     * @param reason    alasan penolakan (tidak boleh null atau kosong)
     * @return {@code true} jika status berhasil diperbarui menjadi {@link BookingStatus#REJECTED}
     */
    public boolean rejectBooking(Admin admin, int bookingId, String reason) {
        if (admin == null || bookingId <= 0 || reason == null || reason.isBlank()) {
            return false;
        }
        Booking booking = bookingRepository.findById(bookingId);
        if (booking == null || !admin.canApprove(booking)) {
            return false;
        }

        BookingStatus previousStatus = booking.getStatus();
        String previousReason = booking.getRejectionReason();
        booking.updateStatus(BookingStatus.REJECTED);
        booking.setRejectionReason(reason.trim());
        boolean updated = bookingRepository.update(booking);
        if (!updated) {
            booking.updateStatus(previousStatus);
            booking.setRejectionReason(previousReason);
        }
        return updated;
    }

    /**
     * Membatalkan peminjaman milik mahasiswa tertentu yang masih berstatus
     * {@link BookingStatus#PENDING} atau {@link BookingStatus#APPROVED}.
     *
     * @param student   mahasiswa pemilik peminjaman
     * @param bookingId ID peminjaman yang akan dibatalkan
     * @return {@code true} jika status berhasil diperbarui menjadi {@link BookingStatus#CANCELLED}
     */
    public boolean cancelBooking(Student student, int bookingId) {
        if (student == null || student.getId() <= 0 || bookingId <= 0) {
            return false;
        }
        if (!student.isLoggedIn()) {
            return false;
        }
        Booking booking = bookingRepository.findById(bookingId);
        if (booking == null) {
            return false;
        }
        if (booking.getStudentId() != student.getId()) {
            return false;
        }
        BookingStatus currentStatus = booking.getStatus();
        if (currentStatus != BookingStatus.PENDING && currentStatus != BookingStatus.APPROVED) {
            return false;
        }

        booking.cancel();
        boolean updated = bookingRepository.update(booking);
        if (!updated) {
            booking.updateStatus(currentStatus);
        }
        return updated;
    }

    /**
     * Mengambil seluruh pengajuan peminjaman yang menunggu persetujuan.
     *
     * @return daftar peminjaman berstatus PENDING
     */
    public List<Booking> getPendingBookings() {
        return bookingRepository.findByStatus(BookingStatus.PENDING);
    }

    /**
     * Mengembalikan instance {@link BookingRepository} yang digunakan layanan ini.
     *
     * @return repository peminjaman
     */
    public BookingRepository getBookingRepository() {
        return bookingRepository;
    }

    private static boolean isTimeOverlap(LocalDateTime startA, LocalDateTime endA,
                                         LocalDateTime startB, LocalDateTime endB) {
        if (startA == null || endA == null || startB == null || endB == null) {
            return false;
        }
        return startA.isBefore(endB) && endA.isAfter(startB);
    }
}
