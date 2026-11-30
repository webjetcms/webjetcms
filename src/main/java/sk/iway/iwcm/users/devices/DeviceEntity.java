package sk.iway.iwcm.users.devices;

import java.time.Instant;

import org.eclipse.persistence.annotations.Convert;
import org.eclipse.persistence.annotations.Converter;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.system.jpa.InstantTimestampConverter;

/**
 * Stores a user's browser recognition and its latest new-device notice.
 * Dates are converted through JDBC timestamps because jTDS returns SQL Server DATETIME2 values as strings.
 */
@Entity
@Table(name = "user_login_devices")
@Cacheable(false)
@Converter(name = "deviceInstantTimestamp", converterClass = InstantTimestampConverter.class)
@Getter
@Setter
public class DeviceEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "device_id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    @JsonIgnore
    private int userId;

    @Column(name = "token_hash", nullable = false, length = 64)
    @JsonIgnore
    private String tokenHash;

    /** Creation time of the latest notice, refreshed when the browser is detected again. */
    @Column(name = "create_date", nullable = false)
    @Convert("deviceInstantTimestamp")
    private Instant createDate;

    /** Latest successful login, matching the retained IP address and location. */
    @Column(name = "last_seen", nullable = false)
    @Convert("deviceInstantTimestamp")
    private Instant lastSeen;

    @Column(name = "browser_name", length = 128)
    private String browserName;

    @Column(name = "browser_version", length = 64)
    private String browserVersion;

    @Column(name = "operating_system", length = 128)
    private String operatingSystem;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    /** Unverified city and country from the latest successful login. */
    @Column(name = "location", length = 160)
    private String location;

    @Column(name = "confirmed_at")
    @Convert("deviceInstantTimestamp")
    private Instant confirmedAt;

    @Column(name = "reported_at")
    @Convert("deviceInstantTimestamp")
    private Instant reportedAt;

    @Column(name = "confirmation_hash", length = 64)
    @JsonIgnore
    private String confirmationHash;

    @Column(name = "confirmation_expires")
    @Convert("deviceInstantTimestamp")
    @JsonIgnore
    private Instant confirmationExpires;

    @Column(name = "code_hash", length = 64)
    @JsonIgnore
    private String codeHash;

    @Column(name = "code_expires")
    @Convert("deviceInstantTimestamp")
    @JsonIgnore
    private Instant codeExpires;

    @Column(name = "code_attempts", nullable = false)
    @JsonIgnore
    private int codeAttempts;

    /** Returns the notice deadline without storing a separate expiration column. */
    @Transient
    public long getExpiresAt() {
        return createDate.toEpochMilli() + DeviceService.NOTICE_AGE;
    }
}
