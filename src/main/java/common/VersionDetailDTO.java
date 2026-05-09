package common;

import java.io.Serial;
import java.io.Serializable;

/** Pending version + human-readable diff vs last published snapshot. */
public class VersionDetailDTO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private CityVersion version;
    private String diffSummary;

    public VersionDetailDTO() {}

    public VersionDetailDTO(CityVersion version, String diffSummary) {
        this.version = version;
        this.diffSummary = diffSummary;
    }

    public CityVersion getVersion() { return version; }
    public void setVersion(CityVersion version) { this.version = version; }
    public String getDiffSummary() { return diffSummary; }
    public void setDiffSummary(String diffSummary) { this.diffSummary = diffSummary; }
}
