package vn.quankhu.baove.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface EventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(EventEntity e);

    @Query("SELECT * FROM pending_events ORDER BY createdAtMs ASC LIMIT :limit")
    List<EventEntity> oldest(int limit);

    @Query("DELETE FROM pending_events WHERE eventCode IN (:codes)")
    void deleteByCodes(List<String> codes);

    @Query("UPDATE pending_events SET attempts = attempts + 1 WHERE eventCode IN (:codes)")
    void incrementAttempts(List<String> codes);

    @Query("DELETE FROM pending_events WHERE createdAtMs < :cutoffMs")
    void deleteOlderThan(long cutoffMs);

    @Query("SELECT COUNT(*) FROM pending_events")
    int count();
}