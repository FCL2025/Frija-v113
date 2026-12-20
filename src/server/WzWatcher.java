package server;

import handling.world.World;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ScheduledFuture;
import provider.WzXML.XMLWZFile;

/**
 * Notices changes in the {@code wz} directory and has {@link WzReload} read the
 * affected files again, once nothing has changed for a whole poll. So a
 * conversion of thousands of files is read once, at its end.
 *
 * <p>Windows reports changes of the whole tree through one handle on
 * {@code wz}. Don't watch the directories below it one by one: an open handle
 * would keep the owner from renaming or replacing {@code Character2.wz}. Other
 * systems can't do this; there {@code !reloadwz} is the only way.
 */
public final class WzWatcher {

    private static final System.Logger LOG = System.getLogger(WzWatcher.class.getName());

    private static final long POLL_MILLIS = 2_000;

    private static WatchService service;
    private static ScheduledFuture<?> task;
    /** Changed, but not read again yet. */
    private static final Set<String> pending = new TreeSet<>();

    private WzWatcher() {
    }

    public static synchronized void start() {
        if (service != null) {
            return;
        }
        final Path wz = Path.of(System.getProperty("net.sf.odinms.wzpath"));
        try {
            service = wz.getFileSystem().newWatchService();
            wz.register(service, new WatchEvent.Kind<?>[]{StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY}, wholeTree());
            task = Timer.ETC.register(WzWatcher::poll, POLL_MILLIS, POLL_MILLIS);
        } catch (final IOException | ReflectiveOperationException | UnsupportedOperationException e) {
            LOG.log(System.Logger.Level.WARNING, "[WZ] 無法監看 " + wz + "，更新檔案後請用 !reloadwz：" + e);
            stop();
        }
    }

    /** By name, because naming the class in the code is a compiler warning that can't be suppressed. */
    private static WatchEvent.Modifier wholeTree() throws ReflectiveOperationException {
        return (WatchEvent.Modifier) Class.forName("com.sun.nio.file.ExtendedWatchEventModifier").getField("FILE_TREE").get(null);
    }

    public static synchronized void stop() {
        if (task != null) {
            task.cancel(false);
            task = null;
        }
        if (service != null) {
            try {
                service.close();
            } catch (final IOException e) {
                // Nothing left to do with it
            }
            service = null;
        }
        pending.clear();
    }

    private static synchronized void poll() {
        if (World.isShutDown || service == null) {
            return;
        }
        boolean changed = false;
        for (WatchKey key = service.poll(); key != null; key = service.poll()) {
            for (final WatchEvent<?> event : key.pollEvents()) {
                final Set<String> names = affected(event.kind(), (Path) event.context());
                changed |= !names.isEmpty();
                pending.addAll(names);
            }
            key.reset();
        }
        if (changed || pending.isEmpty()) {
            return;
        }
        final Set<String> names = new TreeSet<>(pending);
        pending.clear();
        WzReload.reload(names);
    }

    /** The WZ files a change concerns, without number and extension. */
    static Set<String> affected(final WatchEvent.Kind<?> kind, final Path path) {
        if (kind == StandardWatchEventKinds.OVERFLOW || path == null) {
            return WzReload.sources(); // too many changes to list them
        }
        // A directory is "modified" by every file in it, and those are reported themselves
        if (kind == StandardWatchEventKinds.ENTRY_MODIFY && !path.toString().endsWith(".xml")) {
            return Set.of();
        }
        final String name = XMLWZFile.baseName(path.getName(0).toString());
        return name != null && WzReload.sources().contains(name) ? Set.of(name) : Set.of();
    }
}
