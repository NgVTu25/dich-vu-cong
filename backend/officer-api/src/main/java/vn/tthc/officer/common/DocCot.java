/* Đọc cột của ResultSet, dùng chung cho các câu SQL viết tay. */
package vn.tthc.officer.common;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

public final class DocCot {

    private DocCot() {
    }

    public static Instant layThoiDiem(ResultSet rs, String tenCot) throws SQLException {
        Timestamp thoiDiem = rs.getTimestamp(tenCot);
        return thoiDiem == null ? null : thoiDiem.toInstant();
    }
}
