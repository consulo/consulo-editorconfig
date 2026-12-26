// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.plugincomponents;

import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.ServiceAPI;
import consulo.annotation.component.ServiceImpl;
import consulo.application.Application;
import consulo.component.util.SimpleModificationTracker;
import consulo.language.codeStyle.CodeStyle;
import consulo.logging.Logger;
import consulo.project.Project;
import consulo.util.lang.StringUtil;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.util.VirtualFileUtil;
import jakarta.inject.Singleton;
import org.ec4j.core.EditorConfigLoader;
import org.ec4j.core.Resource;
import org.ec4j.core.model.Ec4jPath;
import org.ec4j.core.model.EditorConfig;
import org.ec4j.core.model.Property;
import org.ec4j.core.model.Section;
import org.ec4j.core.parser.ParseException;
import org.editorconfig.settings.EditorConfigSettings;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The parsed {@code .editorconfig} files. They are read through the virtual file system and kept until one of them changes, which
 * this service tells as a modification tracker.
 */
@Singleton
@ServiceAPI(ComponentScope.APPLICATION)
@ServiceImpl
public class EditorConfigPropertiesService extends SimpleModificationTracker {
    public static final String FILE_NAME = ".editorconfig";

    private static final Logger LOG = Logger.getInstance(EditorConfigPropertiesService.class);

    private record Config(VirtualFile dir, VirtualFile file, EditorConfig parsed) {
    }

    /**
     * What a directory has.
     *
     * @param file   {@code null} if there is no {@code .editorconfig}
     * @param config {@code null} if there is none, or it is broken
     */
    private record Entry(@Nullable VirtualFile file, @Nullable Config config) {
    }

    // by the url of the directory
    private final Map<String, Entry> myCache = new ConcurrentHashMap<>();

    public static EditorConfigPropertiesService getInstance() {
        return Application.get().getInstance(EditorConfigPropertiesService.class);
    }

    /**
     * @return the properties for the file, empty when the support is turned off in the code style of the project
     */
    public Map<String, String> getEnabledProperties(Project project, VirtualFile file) {
        return EditorConfigSettings.isEnabled(CodeStyle.getSettings(project)) ? getProperties(file) : Map.of();
    }

    /**
     * @return names in lower case and values as they are written, of the sections which match the file. The nearest file and the last
     * section win, a property which is unset there is left out
     */
    public Map<String, String> getProperties(VirtualFile file) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Config config : getConfigs(file).reversed()) {
            String path = VirtualFileUtil.getRelativePath(file, config.dir());
            if (path == null) {
                continue;
            }

            Ec4jPath relativePath = Ec4jPath.Ec4jPaths.of(path);
            for (Section section : config.parsed().getSections()) {
                if (section.match(relativePath)) {
                    addProperties(section, result);
                }
            }
        }
        return result;
    }

    private static void addProperties(Section section, Map<String, String> result) {
        for (Property property : section.getProperties().values()) {
            String name = property.getName().toLowerCase(Locale.ROOT);
            String value = StringUtil.notNullize(property.getSourceValue()).trim();
            // the order tells which one was written last
            result.remove(name);
            if (!value.isEmpty() && !value.equalsIgnoreCase("unset")) {
                result.put(name, value);
            }
        }
    }

    /**
     * @return the {@code .editorconfig} files which have a say about the file, the nearest one first
     */
    public List<VirtualFile> getEditorConfigs(VirtualFile file) {
        return getConfigs(file).stream().map(Config::file).toList();
    }

    private List<Config> getConfigs(VirtualFile file) {
        List<Config> result = new ArrayList<>();
        for (VirtualFile dir = file.isDirectory() ? file : file.getParent(); dir != null; dir = dir.getParent()) {
            Entry entry = getEntry(dir);
            if (entry.file() == null) {
                continue;
            }
            Config config = entry.config();
            if (config == null) {
                // it could have been the root, so the ones above can't be asked
                break;
            }

            result.add(config);
            if (config.parsed().isRoot()) {
                break;
            }
        }
        return result;
    }

    private Entry getEntry(VirtualFile dir) {
        Entry entry = myCache.get(dir.getUrl());
        if (entry == null) {
            long modificationCount = getModificationCount();
            entry = readEntry(dir);
            // a file which was changed while it was read must not be kept
            if (modificationCount == getModificationCount()) {
                myCache.put(dir.getUrl(), entry);
            }
        }

        return entry;
    }

    private static Entry readEntry(VirtualFile dir) {
        VirtualFile file = dir.findChild(FILE_NAME);
        if (file == null || file.isDirectory()) {
            return new Entry(null, null);
        }
        EditorConfig parsed = parse(file);
        return new Entry(file, parsed == null ? null : new Config(dir, file, parsed));
    }

    private static @Nullable EditorConfig parse(VirtualFile file) {
        try {
            String text = StringUtil.trimStart(new String(file.contentsToByteArray(), StandardCharsets.UTF_8), "\uFEFF");
            return EditorConfigLoader.default_().load(Resource.Resources.ofString(FILE_NAME, text));
        }
        catch (IOException e) {
            LOG.warn(e);
        }
        catch (ParseException e) {
            LOG.debug(e);
        }
        return null;
    }

    void clearCache() {
        incModificationCount();
        myCache.clear();
    }
}
