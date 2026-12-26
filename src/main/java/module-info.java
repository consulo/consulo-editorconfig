import org.jspecify.annotations.NullMarked;

/**
 * @author VISTALL
 * @since 24/05/2023
 */
@NullMarked
module org.editorconfig.consulo {
    requires consulo.application.api;
    requires consulo.component.api;
    requires consulo.configurable.api;
    requires consulo.disposer.api;
    requires consulo.document.api;
    requires consulo.file.editor.api;
    requires consulo.language.api;
    requires consulo.language.code.style.api;
    requires consulo.language.code.style.ui.api;
    requires consulo.localize.api;
    requires consulo.logging.api;
    requires consulo.module.content.api;
    requires consulo.platform.api;
    requires consulo.project.api;
    requires consulo.project.ui.api;
    requires consulo.search.everywhere.api;
    requires consulo.ui.api;
    requires consulo.ui.ex.api;
    requires consulo.util.lang;
    requires consulo.virtual.file.system.api;

    requires ec4j.core;

    opens org.editorconfig.settings to consulo.util.xml.serializer;
}
