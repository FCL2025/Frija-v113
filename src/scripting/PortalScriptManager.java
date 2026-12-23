/*
 This file is part of the OdinMS Maple Story Server
 Copyright (C) 2008 ~ 2010 Patrick Huy <patrick.huy@frz.cc> 
 Matthias Butz <matze@odinms.de>
 Jan Christian Meyer <vimes@odinms.de>

 This program is free software: you can redistribute it and/or modify
 it under the terms of the GNU Affero General Public License version 3
 as published by the Free Software Foundation. You may not use, modify
 or distribute this program under any other version of the
 GNU Affero General Public License.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 GNU Affero General Public License for more details.

 You should have received a copy of the GNU Affero General Public License
 along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package scripting;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import javax.script.CompiledScript;

import client.MapleClient;
import server.MaplePortal;
import tools.FileoutputUtil;

public class PortalScriptManager {

    private static final System.Logger LOG = System.getLogger(PortalScriptManager.class.getName());

    private static final PortalScriptManager instance = new PortalScriptManager();
    /**
     * One entry per portal script name, evaluated on demand by whichever
     * Maple-Handler-N thread first walks into that portal, and again as soon as
     * the file has changed. {@code !reloadportal} drops them all.
     *
     * <p>A name with no file behind it - or one whose script failed to compile
     * - is kept as an entry without a script. That negative has to keep
     * working: without it every step into such a portal would read and
     * recompile a script file.
     *
     * <p>Unlike NPC and quest scripts, a portal script has no per-player state
     * to keep apart - one {@link PortalScript} is shared by everyone who steps
     * on the portal, as it always was - so there is one {@link ScriptScope} per
     * name here rather than one per entry.
     */
    private final Map<String, Entry> scripts = new ConcurrentHashMap<>();

    /** Both are null if there is no file. */
    private record Entry(ScriptCache.Stamp stamp, PortalScript script) {
    }

    static {
        // Asked for here on purpose, and left to throw. Without it a missing
        // Nashorn takes every portal in the game down inside a bare
        // ExceptionInInitializerError with no hint as to why; with it, the
        // message names the jars that are not on the classpath.
        ScriptCache.requireEngine();
    }

    public final static PortalScriptManager getInstance() {
        return instance;
    }

    private final PortalScript getPortalScript(final String scriptName) {
        final String scriptPath = "Libs/scripts/portal/" + scriptName + ".js";
        final ScriptCache.Stamp stamp = ScriptCache.stamp(scriptPath);
        final Entry cached = scripts.get(scriptName);
        if (cached != null && Objects.equals(cached.stamp(), stamp)) {
            return cached.script();
        }

        final CompiledScript compiled = ScriptCache.compiled(scriptPath);
        if (compiled == null) {
            scripts.put(scriptName, new Entry(stamp, null));
            return null;
        }
        PortalScript script = null;
        try {
            final ScriptScope scope = ScriptCache.newScope();
            scope.run(compiled);
            script = scope.getInterface(PortalScript.class);
        } catch (final Exception e) {
            LOG.log(System.Logger.Level.ERROR, "Error executing Portalscript: " + scriptName + ":" + e);
            FileoutputUtil.log(FileoutputUtil.ScriptEx_Log, "Error executing Portal script. (" + scriptName + ") " + e);
        }
        // Miss-then-put, not computeIfAbsent: evaluating a script under the
        // map's bin lock would block everyone else who missed in the same bin,
        // and the script's own top-level code runs in there. Two threads
        // entering the same portal at once evaluate it twice and the second one
        // wins; both callers get a working script.
        scripts.put(scriptName, new Entry(stamp, script));
        return script;
    }

    public final void executePortalScript(final MaplePortal portal, final MapleClient c) {
        final PortalScript script = getPortalScript(portal.getScriptName());

        if (script != null) {
            try {
                script.enter(new PortalPlayerInteraction(c, portal));
            } catch (Exception e) {
                LOG.log(System.Logger.Level.ERROR, "Error entering Portalscript: " + portal.getScriptName() + ":" + e);
            }
        } else {
            // WARNING, not INFO: a portal with no script behind it does nothing
            // at all when a player steps on it.
            LOG.log(System.Logger.Level.WARNING, "Unhandled portal script " + portal.getScriptName() + " on map " + c.getPlayer().getMapId());
            FileoutputUtil.log(FileoutputUtil.ScriptEx_Log, "Unhandled portal script " + portal.getScriptName() + " on map " + c.getPlayer().getMapId());
        }
    }

    /**
     * Drops both halves: the {@link PortalScript} objects here and the compiled
     * scripts behind them.
     */
    public final void clearScripts() {
        scripts.clear();
        ScriptCache.clearKind("portal");
    }
}
