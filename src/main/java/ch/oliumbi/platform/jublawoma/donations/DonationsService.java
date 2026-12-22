package ch.oliumbi.platform.jublawoma.donations;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationsService {

    private final JdbcTemplate jdbc;

    public DonationsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public DonationsResponse current() {
        // The database clock is the single authority for the active window,
        // matching the commitment write path and the public reference.
        var donations = jdbc.query("""
                SELECT id, title, description, contact, starts_at, ends_at
                FROM jublawoma.donation
                WHERE starts_at <= now() AND ends_at >= now()
                ORDER BY created_at DESC, id ASC
                LIMIT 1
                """, (resultSet, row) -> new DonationRow(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getString("contact"),
                resultSet.getObject("starts_at", OffsetDateTime.class),
                resultSet.getObject("ends_at", OffsetDateTime.class)));
        if (donations.isEmpty()) {
            return new DonationsResponse(null, List.of());
        }

        var donation = donations.getFirst();
        var items = jdbc.query("""
                SELECT i.id,
                       i.name,
                       i.detail,
                       i.quantity::text AS quantity,
                       i.step::text AS step,
                       i.unit,
                       COALESCE(SUM(c.quantity), 0)::text AS committed
                FROM jublawoma.donation_item i
                LEFT JOIN jublawoma.donation_commitment c ON c.donation_item_id = i.id
                WHERE i.donation_id = ?
                GROUP BY i.id
                ORDER BY i.created_at ASC, i.id ASC
                """, (resultSet, row) -> new DonationItemAvailability(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("name"),
                resultSet.getString("detail"),
                resultSet.getString("quantity"),
                resultSet.getString("step"),
                resultSet.getString("unit"),
                DonationDecimals.remaining(
                        resultSet.getString("quantity"),
                        resultSet.getString("committed"))),
                donation.id());

        return new DonationsResponse(
                new DonationSummary(
                        donation.id().toString(),
                        donation.title(),
                        donation.description(),
                        donation.contact(),
                        donation.startsAt().toString(),
                        donation.endsAt().toString()),
                items);
    }

    private record DonationRow(
            UUID id,
            String title,
            String description,
            String contact,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {
    }
}
