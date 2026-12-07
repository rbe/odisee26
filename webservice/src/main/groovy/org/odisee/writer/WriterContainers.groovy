package org.odisee.writer

import com.sun.star.container.XNameAccess
import com.sun.star.lang.XComponent
import com.sun.star.text.XTextFieldsSupplier
import com.sun.star.text.XTextTablesSupplier
import com.sun.star.uno.UnoRuntime

/**
 * The text tables and the field masters of one open Writer document.
 * LibreOffice gives each of them as a container that follows the document, so one request for
 * each container is enough for all instructions of a document. A table and a field are still
 * looked up by name for each instruction, so a macro that adds or removes one is seen.
 */
final class WriterContainers {

    private static final String KEY = 'writerContainers'

    private final XComponent component

    private XNameAccess tables

    private XNameAccess masters

    private WriterContainers(XComponent component) {
        this.component = component
    }

    /**
     * The containers of {@code component}. {@code arg} is the state of one document and keeps them.
     */
    static WriterContainers of(Map arg, XComponent component) {
        Object kept = arg?.get(KEY)
        if (kept instanceof WriterContainers && ((WriterContainers) kept).component.is(component)) {
            return (WriterContainers) kept
        }
        WriterContainers containers = new WriterContainers(component)
        if (arg != null) {
            arg.put(KEY, containers)
        }
        containers
    }

    XNameAccess textTables() {
        if (tables == null && component != null) {
            XTextTablesSupplier supplier = UnoRuntime.queryInterface(XTextTablesSupplier, component)
            tables = supplier?.textTables
        }
        tables
    }

    XNameAccess textFieldMasters() {
        if (masters == null && component != null) {
            XTextFieldsSupplier supplier = UnoRuntime.queryInterface(XTextFieldsSupplier, component)
            masters = supplier?.textFieldMasters
        }
        masters
    }

}
