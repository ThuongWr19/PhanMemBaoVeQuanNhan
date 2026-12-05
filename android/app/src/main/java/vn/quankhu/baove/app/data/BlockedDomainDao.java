package vn.quankhu.baove.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BlockedDomainDao {
    @Query("SELECT * FROM blocked_domains")
    List<BlockedDomain> getAll();

    @Query("SELECT domain FROM blocked_domains")
    List<String> getAllDomains();

    @Query("SELECT COUNT(*) FROM blocked_domains")
    int count();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<BlockedDomain> domains);

    @Query("DELETE FROM blocked_domains")
    void clearAll();
}