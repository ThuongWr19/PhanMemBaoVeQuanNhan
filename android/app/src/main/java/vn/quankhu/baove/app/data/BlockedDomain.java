package vn.quankhu.baove.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "blocked_domains")
public class BlockedDomain {
    @PrimaryKey
    @NonNull
    public String domain;
    public String category;

    public BlockedDomain(@NonNull String domain, String category) {
        this.domain = domain;
        this.category = category;
    }
}