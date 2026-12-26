/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.editorconfig.configmanagement.extended;

import consulo.language.Language;
import consulo.language.codeStyle.CodeStyleConstraints;
import consulo.language.codeStyle.CodeStyleFileLayer;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.GeneralCodeStyle;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.logging.Logger;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Puts the properties of {@code .editorconfig} into the code style of a file: the ones every editor knows, {@code ij_any_x} and
 * {@code ij_x} for all languages, and {@code ij_<language>_x} for a single one.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
final class EditorConfigCodeStyle {
    private static final Logger LOG = Logger.getInstance(EditorConfigCodeStyle.class);

    private static final String IDE_PREFIX = "ij_";
    private static final String ANY_PREFIX = "any_";

    private static final String INDENT_STYLE = "indent_style";
    private static final String INDENT_SIZE = "indent_size";
    private static final String TAB_WIDTH = "tab_width";
    private static final String CONTINUATION_INDENT_SIZE = "continuation_indent_size";
    private static final String MAX_LINE_LENGTH = "max_line_length";

    /**
     * The only ones which are taken without a prefix.
     */
    private static final Set<String> GENERAL_NAMES = Set.of(
        INDENT_STYLE,
        INDENT_SIZE,
        TAB_WIDTH,
        CONTINUATION_INDENT_SIZE,
        MAX_LINE_LENGTH
    );

    private record LanguageName(Language language, String name) {
    }

    private final CodeStyleFileLayer myLayer;
    private final CodeStyleSettings mySettings;
    private final Map<String, String> myCommon = new LinkedHashMap<>();
    private final Map<Language, Map<String, String>> myByLanguage = new LinkedHashMap<>();

    private EditorConfigCodeStyle(CodeStyleFileLayer layer, CodeStyleSettings settings) {
        myLayer = layer;
        mySettings = settings;
    }

    /**
     * @param language the language of the file, a size which is not told is taken from its settings
     */
    static void fill(CodeStyleFileLayer layer, CodeStyleSettings settings, Language language, Map<String, String> properties) {
        EditorConfigCodeStyle codeStyle = new EditorConfigCodeStyle(layer, settings);
        properties.forEach(codeStyle::add);
        codeStyle.apply(null, language, codeStyle.myCommon);
        codeStyle.myByLanguage.forEach((ownLanguage, values) -> codeStyle.apply(ownLanguage, ownLanguage, values));
    }

    private void add(String key, String text) {
        // an empty list
        String value = text.equals("none") ? "" : text;
        if (value.isEmpty() && !key.endsWith("_" + GeneralCodeStyle.VISUAL_GUIDES.getExternalName())) {
            return;
        }
        if (!key.startsWith(IDE_PREFIX)) {
            if (GENERAL_NAMES.contains(key)) {
                myCommon.put(key, value);
            }
            return;
        }

        String name = key.substring(IDE_PREFIX.length());
        LanguageName languageName = name.startsWith(ANY_PREFIX) ? null : findLanguage(name);
        if (languageName != null) {
            myByLanguage.computeIfAbsent(languageName.language(), it -> new LinkedHashMap<>()).put(languageName.name(), value);
        }
        else {
            myCommon.put(name.startsWith(ANY_PREFIX) ? name.substring(ANY_PREFIX.length()) : name, value);
        }
    }

    /**
     * The name of a language may be the beginning of another one, or of an option. So the longest one which has such an option is taken.
     */
    private static @Nullable LanguageName findLanguage(String name) {
        LanguageName result = null;
        for (CodeStyleDescription description : CodeStyleDescription.getAll()) {
            String rest = getRest(name, description.getExternalId());
            if (rest != null && isShorter(rest, result) && (isCommonName(rest) || description.findByExternalName(rest) != null)) {
                result = new LanguageName(description.getLanguage(), rest);
            }
        }
        for (Language language : Language.getRegisteredLanguages()) {
            String rest = getRest(name, CodeStyleDescription.getDefaultExternalId(language));
            // the own options of a language are only known when it has a description
            if (rest != null && isShorter(rest, result) && isCommonName(rest) && CodeStyleDescription.forLanguage(language) == null) {
                result = new LanguageName(language, rest);
            }
        }
        return result;
    }

    private static @Nullable String getRest(String name, String languageId) {
        return !languageId.isEmpty() && name.length() > languageId.length() + 1
            && name.startsWith(languageId) && name.charAt(languageId.length()) == '_' ? name.substring(languageId.length() + 1) : null;
    }

    private static boolean isShorter(String rest, @Nullable LanguageName found) {
        return found == null || rest.length() < found.name().length();
    }

    /**
     * @return whether every language has the option
     */
    private static boolean isCommonName(String name) {
        return INDENT_STYLE.equals(name)
            || StandardCodeStyle.GROUP.findByExternalName(name) != null
            || GeneralCodeStyle.VISUAL_GUIDES.getExternalName().equals(name);
    }

    /**
     * @param target   the language to set the values for, {@code null} for all
     * @param language the language whose tab size is meant when none is told
     */
    private void apply(@Nullable Language target, Language language, Map<String, String> values) {
        if (values.isEmpty()) {
            return;
        }

        Map<String, String> rest = new HashMap<>(values);
        if (rest.containsKey(INDENT_STYLE) || rest.containsKey(INDENT_SIZE) || rest.containsKey(TAB_WIDTH)) {
            applyIndents(target, language, values);
        }
        rest.keySet().removeAll(Set.of(INDENT_STYLE, INDENT_SIZE, TAB_WIDTH));

        if ("off".equals(rest.get(MAX_LINE_LENGTH))) {
            rest.put(MAX_LINE_LENGTH, String.valueOf(CodeStyleConstraints.MAX_RIGHT_MARGIN));
        }
        rest.forEach((name, value) -> set(target, name, value));
    }

    private void applyIndents(@Nullable Language target, Language language, Map<String, String> values) {
        // a language may tell only one of them itself
        String style = values.getOrDefault(INDENT_STYLE, myCommon.get(INDENT_STYLE));
        String size = values.getOrDefault(INDENT_SIZE, myCommon.get(INDENT_SIZE));
        String tabWidth = values.getOrDefault(TAB_WIDTH, myCommon.get(TAB_WIDTH));

        boolean tabs = "tab".equalsIgnoreCase(style);
        if (tabs || "space".equalsIgnoreCase(style)) {
            set(target, StandardCodeStyle.USE_TAB_CHARACTER, String.valueOf(tabs));
        }

        if (tabWidth != null) {
            set(target, StandardCodeStyle.TAB_SIZE, tabWidth);
        }
        // one indent is one tab then
        boolean sizeOfTab = "tab".equalsIgnoreCase(size) || tabs && (size == null || tabWidth != null);
        if (sizeOfTab) {
            size = tabWidth != null ? tabWidth : String.valueOf(mySettings.getLanguageIndentOptions(language).TAB_SIZE);
        }
        else if (size != null && tabWidth == null) {
            set(target, StandardCodeStyle.TAB_SIZE, size);
        }

        if (size != null) {
            set(target, StandardCodeStyle.INDENT_SIZE, size);
            if (!values.containsKey(CONTINUATION_INDENT_SIZE) && !myCommon.containsKey(CONTINUATION_INDENT_SIZE)) {
                set(target, StandardCodeStyle.CONTINUATION_INDENT_SIZE, size);
            }
        }
    }

    private void set(@Nullable Language target, String name, String value) {
        CodeStyleDescription description = target == null ? null : CodeStyleDescription.forLanguage(target);
        CodeStyleProperty<?> property = description == null
            ? StandardCodeStyle.GROUP.findByExternalName(name)
            : description.findByExternalName(name);
        if (property == null && (target == null || GeneralCodeStyle.VISUAL_GUIDES.getExternalName().equals(name))) {
            property = GeneralCodeStyle.GROUP.findByExternalName(name);
        }
        if (property != null) {
            set(target, property, value);
        }
    }

    private void set(@Nullable Language target, CodeStyleProperty<?> property, String value) {
        // the words are written in any case
        if (!myLayer.setFromText(target, property, value) && !myLayer.setFromText(target, property, value.toLowerCase(Locale.ROOT))) {
            LOG.debug("Not a value of " + property.getExternalName() + ": " + value);
        }
    }
}
