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
package provider.WzXML;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import provider.MapleData;
import provider.MapleDataDirectoryEntry;
import provider.MapleDataProvider;

/**
 * {@code X.wz} together with its numbered parts {@code X2.wz} to
 * {@code X99.wz}, which the client reads as one file as well. If several parts
 * have the same image, the highest number wins.
 */
public class XMLWZFile implements MapleDataProvider {

    private static final Pattern PART = Pattern.compile("(.+?)([2-9]|[1-9][0-9])?\\.wz", Pattern.CASE_INSENSITIVE);

    /** The directories, highest number first, and everything that is in them. */
    private record Contents(List<File> parts, WZDirectoryEntry tree) {
    }

    private final File root;
    private volatile Contents contents;

    public XMLWZFile(File fileIn) {
        root = fileIn;
        contents = read(fileIn);
    }

    /** {@code Character} for {@code Character.wz} and {@code Character2.wz}, null for any other name. */
    public static String baseName(final String directory) {
        final Matcher m = PART.matcher(directory);
        return m.matches() ? m.group(1) : null;
    }

    /**
     * Looks again which parts and files exist. If that fails, the old list
     * stays. {@link #getData} doesn't need this for a changed file, because it
     * always reads from the disk.
     */
    public void refresh() {
        contents = read(root);
    }

    /** The directories {@code root} consists of, highest number first. */
    public static List<File> parts(final File root) {
        final List<File> parts = new ArrayList<>();
        final String base = baseName(root.getName());
        final File[] siblings = base == null ? null : root.getAbsoluteFile().getParentFile().listFiles(File::isDirectory);
        if (siblings != null) {
            for (final File dir : siblings) {
                if (base.equalsIgnoreCase(baseName(dir.getName())) && !dir.getName().equalsIgnoreCase(root.getName())) {
                    parts.add(dir);
                }
            }
        }
        parts.sort(Comparator.comparingInt(XMLWZFile::number).reversed());
        parts.add(root);
        return parts;
    }

    private static Contents read(final File root) {
        final List<File> parts = parts(root);
        final WZDirectoryEntry tree = new WZDirectoryEntry(root.getName(), 0, 0, null);
        for (final File part : parts) {
            fillMapleDataEntitys(part, tree);
        }
        return new Contents(List.copyOf(parts), tree);
    }

    private static int number(final File part) {
        final Matcher m = PART.matcher(part.getName());
        return m.matches() && m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
    }

    private static void fillMapleDataEntitys(File lroot, WZDirectoryEntry wzdir) {
        final File[] files = lroot.listFiles();
        if (files == null) {
            throw new RuntimeException("Directory " + lroot.getAbsolutePath() + " does not exist");
        }
        for (File file : files) {
            String fileName = file.getName();

            // The name first, because isDirectory() asks the disk for every single file
            if (fileName.endsWith(".xml")) { // get the real size here?
                final String name = fileName.substring(0, fileName.length() - 4);
                if (wzdir.getEntry(name) == null) {
                    wzdir.addFile(new WZFileEntry(name, 0, 0, wzdir));
                }
            } else if (!fileName.endsWith(".img") && file.isDirectory()) {
                WZDirectoryEntry dir = (WZDirectoryEntry) wzdir.getEntry(fileName);
                if (dir == null) {
                    dir = new WZDirectoryEntry(fileName, 0, 0, wzdir);
                    wzdir.addDirectory(dir);
                }
                fillMapleDataEntitys(file, dir);
            }
        }
    }

    @Override
    public MapleData getData(String path) {
        for (final File part : contents.parts()) {
            final File dataFile = new File(part, path + ".xml");
            if (part != root && !dataFile.isFile()) {
                continue;
            }
            try (FileInputStream fis = new FileInputStream(dataFile)) {
                return new XMLDomMapleData(fis, new File(part, path).getParentFile());
            } catch (FileNotFoundException e) {
                // Not in this part
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        throw new RuntimeException("Datafile " + path + " does not exist in " + root.getAbsolutePath());
    }

    @Override
    public MapleDataDirectoryEntry getRoot() {
        return contents.tree();
    }
}
