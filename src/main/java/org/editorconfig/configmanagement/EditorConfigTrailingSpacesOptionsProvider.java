// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.configmanagement;

import consulo.annotation.component.ExtensionImpl;
import consulo.fileEditor.TrailingSpacesOptionsProvider;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import jakarta.inject.Inject;
import org.editorconfig.plugincomponents.EditorConfigPropertiesService;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@ExtensionImpl
public class EditorConfigTrailingSpacesOptionsProvider implements TrailingSpacesOptionsProvider {
    private static final String TRIM_TRAILING_WHITESPACE = "trim_trailing_whitespace";
    private static final String INSERT_FINAL_NEWLINE = "insert_final_newline";

    private record FileOptions(@Nullable Boolean trimTrailingSpaces, @Nullable Boolean insertFinalNewLine) implements Options {
        @Override
        public @Nullable Boolean getStripTrailingSpaces() {
            return trimTrailingSpaces;
        }

        @Override
        public @Nullable Boolean getEnsureNewLineAtEOF() {
            return insertFinalNewLine;
        }

        @Override
        public @Nullable Boolean getChangedLinesOnly() {
            return trimTrailingSpaces == null ? null : !trimTrailingSpaces;
        }
    }

    private final EditorConfigPropertiesService myPropertiesService;

    @Inject
    public EditorConfigTrailingSpacesOptionsProvider(EditorConfigPropertiesService propertiesService) {
        myPropertiesService = propertiesService;
    }

    @Override
    public @Nullable Options getOptions(Project project, VirtualFile file) {
        Map<String, String> properties = myPropertiesService.getEnabledProperties(project, file);
        Boolean trimTrailingSpaces = getBoolean(properties, TRIM_TRAILING_WHITESPACE);
        Boolean insertFinalNewLine = getBoolean(properties, INSERT_FINAL_NEWLINE);
        return trimTrailingSpaces == null && insertFinalNewLine == null ? null : new FileOptions(trimTrailingSpaces, insertFinalNewLine);
    }

    private static @Nullable Boolean getBoolean(Map<String, String> properties, String key) {
        String value = properties.get(key);
        if ("true".equalsIgnoreCase(value)) {
            return Boolean.TRUE;
        }
        return "false".equalsIgnoreCase(value) ? Boolean.FALSE : null;
    }
}
