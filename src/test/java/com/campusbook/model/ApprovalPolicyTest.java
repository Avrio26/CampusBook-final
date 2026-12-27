
package com.campusbook.model;

import java.time.LocalDateTime;

public class ApprovalPolicyTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String description, boolean result) {
        if (result) {
            passed++;
            System.out.println("[PASS] " + description);
        } else {
            failed++;
            System.out.println("[FAIL] " + description);
        }
    }

    public static void main(String[] args) {
        Admin admin = new Admin(
                1, "Admin CampusBook",
                "admin@campusbook.test",
                "hashedpassword", "123456"
        );

        Booking booking = new Booking(
                1,
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(1).plusHours(2)
        );

        check(
                "Admin login dapat menyetujui booking PENDING",
                admin.login() && admin.canApprove(booking)
        );

        admin.logout();

        check(
                "Admin yang logout tidak dapat menyetujui booking",
                !admin.canApprove(booking)
        );

        admin.login();
        booking.updateStatus(BookingStatus.APPROVED);

        check(
                "Booking APPROVED tidak dapat disetujui kembali",
                !admin.canApprove(booking)
        );

        check(
                "Booking null tidak dapat disetujui",
                !admin.canApprove(null)
        );

        System.out.println("\nRingkasan: "
                + passed + " LULUS, "
                + failed + " GAGAL");

        if (failed > 0) {
            throw new AssertionError("ApprovalPolicy test gagal.");
        }
    }
}
