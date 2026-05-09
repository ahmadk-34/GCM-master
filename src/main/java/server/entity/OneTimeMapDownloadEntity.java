package server.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "one_time_map_downloads",
        uniqueConstraints = @UniqueConstraint(columnNames = {"purchase_id", "map_id", "download_kind"}))
public class OneTimeMapDownloadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id", nullable = false)
    private PurchaseEntity purchase;

    @Column(name = "map_id", nullable = false)
    private Integer mapId;

    @Column(name = "download_kind", nullable = false, length = 32)
    private String downloadKind;

    @Column(name = "downloaded_at", nullable = false)
    private LocalDateTime downloadedAt = LocalDateTime.now();

    public Integer getId() { return id; }
    public PurchaseEntity getPurchase() { return purchase; }
    public Integer getMapId() { return mapId; }
    public String getDownloadKind() { return downloadKind; }
    public LocalDateTime getDownloadedAt() { return downloadedAt; }

    public void setId(Integer id) { this.id = id; }
    public void setPurchase(PurchaseEntity purchase) { this.purchase = purchase; }
    public void setMapId(Integer mapId) { this.mapId = mapId; }
    public void setDownloadKind(String downloadKind) { this.downloadKind = downloadKind; }
    public void setDownloadedAt(LocalDateTime downloadedAt) { this.downloadedAt = downloadedAt; }
}
