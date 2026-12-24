package vn.quankhu.baove.roster;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Đối chiếu thông tin khai với quân số")
class RosterMatchServiceTest {

    private static final LocalDate DOB = LocalDate.of(2000, 1, 15);

    private static String note(String declaredName, LocalDate declaredBirth) {
        return RosterMatchService.mismatchNote("Đỗ Văn An", DOB, declaredName, declaredBirth);
    }

    @Test
    @DisplayName("Khớp dù khác hoa thường, dấu, khoảng trắng")
    void matchesIgnoringCaseAccentAndSpaces() {
        assertThat(note("Đỗ Văn An", DOB)).isNull();
        assertThat(note("  do  VAN an ", DOB)).isNull();
    }

    @Test
    @DisplayName("Sai họ tên hoặc ngày sinh thì ghi rõ lý do")
    void explainsMismatch() {
        assertThat(note("Đỗ Văn Anh", DOB)).contains("Họ tên").doesNotContain("Ngày sinh");
        assertThat(note("Đỗ Văn An", LocalDate.of(2001, 1, 15)))
                .contains("15/01/2001").contains("15/01/2000").doesNotContain("Họ tên");
    }

    @Test
    @DisplayName("Bỏ trống ngày sinh không được coi là khớp, trừ khi quân số cũng không ghi")
    void blankBirthDate() {
        assertThat(note("Đỗ Văn An", null)).contains("trống");
        assertThat(RosterMatchService.mismatchNote("Đỗ Văn An", null, "Đỗ Văn An", null)).isNull();
    }

    @Test
    @DisplayName("Lý do không vượt độ dài cột")
    void noteFitsColumn() {
        assertThat(note("x".repeat(255), null).length()).isLessThanOrEqualTo(500);
        assertThat(RosterMatchService.notInRoster("9".repeat(600)).length()).isLessThanOrEqualTo(500);
    }
}
