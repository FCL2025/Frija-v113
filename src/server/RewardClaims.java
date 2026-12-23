package server;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Rewards that an account can take only once, table {@code reward_claims}. The
 * name of a reward is made up by the script that gives it.
 */
public final class RewardClaims {

    private static final System.Logger LOG = System.getLogger(RewardClaims.class.getName());

    private RewardClaims() {
    }

    /** An error counts as taken, so that nobody is offered what {@link #claim} would refuse. */
    public static boolean has(final int account, final String reward) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT 1 FROM reward_claims WHERE accountid = ? AND reward = ?")) {
            ps.setInt(1, account);
            ps.setString(2, reward);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "讀取帳號 " + account + " 的獎勵「" + reward + "」失敗", e);
            return true;
        }
    }

    /** The primary key decides, so two characters of an account can't both get it. */
    public static boolean claim(final int account, final String reward) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("INSERT IGNORE INTO reward_claims (accountid, reward) VALUES (?, ?)")) {
            ps.setInt(1, account);
            ps.setString(2, reward);
            return ps.executeUpdate() == 1;
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "記錄帳號 " + account + " 的獎勵「" + reward + "」失敗，沒有發放", e);
            return false;
        }
    }
}
