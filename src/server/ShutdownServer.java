package server;

import java.sql.SQLException;
import java.util.List;

import database.DatabaseConnection;
import handling.channel.ChannelServer;
import handling.login.LoginServer;
import handling.world.Alliance;
import handling.world.Family;
import handling.world.Guild;
import handling.world.World;
import server.panel.PanelServer;

/**
 * Stop accepting, save the world, then let go of the database.
 *
 * <p>{@code !shutdown} and the panel start this as a thread, and {@link #run}
 * ends the JVM when everything is saved. Ctrl+C is the other way around: the
 * JVM is ending already and waits for its hook, so {@link Start.Shutdown} calls
 * {@link #shutdown} itself. The hook used to start a thread for it and return,
 * and the JVM was gone long before that thread had saved anybody.
 *
 * <p>The order used to be wrong in a way that lost writes. {@code closeAll()}
 * ran while the channel shutdowns it had just kicked off were still saving
 * characters on other threads, and the timer pools - seven of the nine, the
 * other two never having been started - were stopped afterwards, so scheduled
 * saves could still be firing into a closed database. Everything that writes
 * now finishes first, and the pool is the last thing to go.
 */
public class ShutdownServer implements Runnable {

    private static final System.Logger LOG = System.getLogger(ShutdownServer.class.getName());

    private static final ShutdownServer instance = new ShutdownServer();
    /** How long to let in-flight character saves finish before pulling the plug. */
    private static final long DRAIN_MILLIS = 5000;

    public static volatile boolean running = false;

    public static ShutdownServer getInstance() {
        return instance;
    }

    @Override
    public void run() {
        shutdown();
        // Never from the hook: System.exit blocks for good in there.
        System.exit(0);
    }

    /**
     * Saves everything and returns. Runs once; a second caller waits until the
     * first one is done, so Ctrl+C during a {@code !shutdown} doesn't cut it off.
     */
    synchronized void shutdown() {
        if (running) { //Run once!
            return;
        }
        running = true;
        World.isShutDown = true;

        // 0. The panel first, before anything below starts tearing down what
        //    its routes read - and well before step 6, which a request that
        //    arrived during the drain would otherwise run into. The
        //    Settings.ini watcher too: a hand edit applied mid-shutdown could
        //    start a channel that is about to be torn down.
        SettingsWatcher.stop();
        WzWatcher.stop();
        PanelServer.stop();

        // 1. Stop accepting anything new.
        try {
            for (final ChannelServer cs : ChannelServer.getAllInstances()) {
                cs.setShutdown();
            }
            LoginServer.shutdown();
        } catch (final Exception e) {
            // ERROR: a channel or the login server may still be accepting.
            LOG.log(System.Logger.Level.ERROR, "Error closing the servers to new connections", e);
        }

        // 2. Disconnect and save every player, channel by channel. Over a
        //    snapshot: shutting a channel down deregisters it.
        for (final int channel : List.copyOf(ChannelServer.getAllInstance())) {
            try {
                ChannelServer.getInstance(channel).shutdown(this);
            } catch (final Exception e) {
                // ERROR: that channel's players may not have been saved.
                LOG.log(System.Logger.Level.ERROR, "Error shutting down channel " + channel, e);
            }
        }

        // 3. Flush the cross-channel state that only lives in memory.
        try {
            Guild.save();
            Alliance.save();
            Family.save();
        } catch (final Exception e) {
            // ERROR, and terse on purpose: this one only ever concatenated the
            // exception. Guild/alliance/family state lives only in memory, so
            // whatever was not flushed is gone.
            LOG.log(System.Logger.Level.ERROR, "THROW" + e);
        }

        // 4. No more scheduled work - including the two pools the old
        //    hand-written list here never knew about.
        Timer.stopAll();

        // 5. Give whatever is still mid-save a moment to land.
        try {
            Thread.sleep(DRAIN_MILLIS);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 6. Only now is nothing left that could want a connection.
        try {
            DatabaseConnection.closeAll();
        } catch (final SQLException e) {
            // ERROR, and terse on purpose: this one only ever concatenated the
            // exception. The JVM exits right after this regardless.
            LOG.log(System.Logger.Level.ERROR, "THROW" + e);
        }
    }
}
