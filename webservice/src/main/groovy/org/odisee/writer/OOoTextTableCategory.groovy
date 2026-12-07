/*
 * Odisee(R)
 *
 * Copyright (C) 2011-2015 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Alle Rechte vorbehalten. Nutzung unterliegt Lizenzbedingungen.
 * All rights reserved. Use is subject to license terms.
 *
 * rbe, 02.02.15 18:35
 */
package org.odisee.writer

import com.sun.star.beans.XPropertySet
import com.sun.star.container.NoSuchElementException
import com.sun.star.container.XNameAccess
import com.sun.star.container.XNamed
import com.sun.star.lang.XComponent
import com.sun.star.table.XCell
import com.sun.star.table.XCellRange
import com.sun.star.table.XTableRows
import com.sun.star.text.XText
import com.sun.star.text.XTextTable
import com.sun.star.text.XTextTablesSupplier
import com.sun.star.uno.Any
import com.sun.star.uno.UnoRuntime
import groovy.util.logging.Log
import org.odisee.api.OdiseeException
import org.odisee.debug.Profile
import org.odisee.document.Coordinate
import org.odisee.uno.UnoCategory

/**
 * Work with Writer's text tables.
 */
@Log
@SuppressWarnings('ReturnNullFromCatchBlock') // null means the table does not exist.
class OOoTextTableCategory {

    private static final String EXCLAMATION_MARK = '!'

    private static final String DOLLAR_SIGN = '$'

    /**
     * Get TextFieldSupplier from OpenOffice document.
     */
    static XTextTablesSupplier textTablesSupplier(XComponent component) {
        Profile.time('OOoTextTableCategory.textTablesSupplier', {
            use(UnoCategory) {
                component.uno(XTextTablesSupplier)
            }
        }) as XTextTablesSupplier
    }

    /**
     * Does a certain TextTable exist?
     */
    static boolean hasTextTable(XComponent component, String name) {
        Profile.time "OOoTextTableCategory.hasTextTable(name=$name)", {
            XTextTablesSupplier xTextTablesSupplier = (XTextTablesSupplier) textTablesSupplier(component)
            xTextTablesSupplier?.textTables?.hasByName(name)
        }
    }

    /**
     * Get a reference to a TextTable.
     */
    static XTextTable getTextTable(XComponent component, String name) {
        Profile.time("OOoTextTableCategory.getTextTable(name=${name})", {
            use(UnoCategory) {
                if (!name) {
                    return null
                }
                XTextTablesSupplier xTextTablesSupplier = component == null ? null : (XTextTablesSupplier) component.uno(XTextTablesSupplier)
                tableByName(xTextTablesSupplier?.textTables, name)
            }
        }) as XTextTable
    }

    /**
     * The table with this name in the text tables of a document, or null.
     */
    static XTextTable tableByName(XNameAccess tables, String name) {
        if (tables == null || !name) {
            return null
        }
        try {
            Object raw = tables.getByName(name)
            if (raw instanceof Any) {
                raw = ((Any) raw).object
            }
            if (raw instanceof XTextTable) {
                return (XTextTable) raw
            }
            raw == null ? null : (XTextTable) UnoRuntime.queryInterface(XTextTable, raw)
        } catch (NoSuchElementException e) {
            log.warning "Cannot find ${name}"
            return null
        }
    }

    /**
     * Get cell of a TextTable.
     */
    static XCell getTextTableCell(XTextTable textTable, Integer row, Integer column) {
        Profile.time("OOoTextTableCategory.getTextTableCell($row, $column)", {
            use(UnoCategory) {
                XCellRange xCellRange = (XCellRange) textTable.uno(XCellRange)
                xCellRange.getCellByPosition(column, row)
            }
        }) as XCell
    }

    /**
     * Get cell of a TextTable.
     */
    static XCell getTextTableCell(XTextTable textTable, String coord) {
        Profile.time("OOoTextTableCategory.getTextTableCell(coord=$coord)", {
            use(UnoCategory) {
                textTable.getCellByName(coord)
            }
        }) as XCell
    }

    /**
     * Get content of a cell in a TextTable.
     */
    static String getTextTableCellContent(XTextTable textTable, Integer row, Integer column) {
        Profile.time "OOoTextTableCategory.getTextTableCellContent(textTable=$textTable, $row, $column)", {
            use(UnoCategory) {
                XCell xCell = getTextTableCell(textTable, row, column)
                if (xCell) {
                    XText xText = (XText) xCell.uno(XText)
                    xText.string
                }
            }
        }
    }

    /**
     * Get content of a cell in a TextTable.
     */
    static String getTextTableCellContent(XTextTable textTable, String coord) {
        Profile.time "OOoTextTableCategory.getTextTableCellContent(textTable=$textTable, coord=$coord)", {
            use(UnoCategory) {
                def xCell = textTable.getTextTableCell(coord)
                if (xCell) {
                    XText xText = (XText) xCell.uno(XText)
                    xText.string
                }
            }
        }
    }

    /**
     * Ensure that a TextTable has enough rows and columns.
     */
    static void ensureTextTableCapacity(XTextTable textTable, Integer row, Integer column) {
        Profile.time "OOoTextTableCategory.ensureTextTableCapacity(textTable=$textTable, $row, $column)", {
            // Check rows; extend table if needed
            if (row > 0) {
                int rowCount = textTable.rows.count - 1 // count is 1-indexed
                if (row > rowCount) {
                    textTable.rows.insertByIndex(rowCount + 1, Math.max(row - rowCount, 1))
                }
            }
            // Check columns in row; add column if needed
            if (column > 0) {
                XTableRows rows = textTable.rows
                Object oRow = rows.getByIndex(row)
                XPropertySet xPropertySet = (XPropertySet) oRow.object
                if (xPropertySet) {
                    // Count columns in a certain row to see if we have to extend
                    // com.sun.star.uno.Any
                    int columnCount = xPropertySet.getPropertyValue('TableColumnSeparators')?.length
                    if (column > columnCount) {
                        // Use column count when extending table as the table might not have same column count as a certain row (splitting)
                        columnCount = textTable.columns.count // count is 1-indexed
                        textTable.columns.insertByIndex(columnCount, Math.max(column - columnCount, 1))
                    }
                }
            }
        }
    }

    /**
     * Ensure that a TextTable has enough rows and columns.
     */
    static void ensureTextTableCapacity(XTextTable textTable, String coord) {
        Profile.time "OOoTextTableCategory.ensureTextTableCapacity(textTable=$textTable, coord=$coord)", {
            // Parse coordinate; does it have a leading dollar sign?
            Map m = coord.contains(EXCLAMATION_MARK) || coord.contains(DOLLAR_SIGN) ? Coordinate.parseCoordinate(coord) : Coordinate.parseCoordinate("!${coord}")
            if (m.containsKey('rowIndex') && m.containsKey('columnIndex')) {
                ensureTextTableCapacity(textTable, m.rowIndex, m.columnIndex)
            }
        }
    }

    /**
     * Set content of a cell in a TextTable; extend rows and columns if needed.
     */
    static void setTextTableCellContent(XTextTable textTable, Integer row, Integer column, Object content) {
        Profile.time "OOoTextTableCategory.setTextTableCellContent(textTable=$textTable, row=$row, column=$column, content=$content)", {
            use(UnoCategory) {
                // A cell that exists needs no check of the row count and the column count.
                XCell xCell = existingCell(textTable, row, column)
                if (xCell == null) {
                    ensureTextTableCapacity(textTable, row, column)
                    xCell = getTextTableCell(textTable, row, column)
                }
                if (xCell) {
                    XText xText = (XText) xCell.uno(XText)
                    xText.string = (content ?: '') as String
                }
            }
        }
    }

    /**
     * The cell at this position, or null when the table does not have it.
     */
    // The rule means java.lang.IndexOutOfBoundsException. This is the checked exception of LibreOffice with the same name.
    @SuppressWarnings('CatchIndexOutOfBoundsException')
    static XCell existingCell(XTextTable textTable, Integer row, Integer column) {
        try {
            XCellRange xCellRange = (XCellRange) UnoRuntime.queryInterface(XCellRange, textTable)
            xCellRange?.getCellByPosition(column, row)
        } catch (com.sun.star.lang.IndexOutOfBoundsException e) {
            // LibreOffice reports a position outside the table this way.
            null
        }
    }

    /**
     * Convenience method for setTextTableCell(XTextTable, ...).
     */
    static void setTextTableCellContent(XComponent component, String textTable, Integer row, Integer column, Object content) {
        Profile.time "OOoTextTableCategory.setTextTableCellContent(component=$component, textTable=$textTable, row=$row, column=$column, content=$content)", {
            XTextTable xTextTable = getTextTable(component, textTable)
            if (xTextTable == null) {
                throw new OdiseeException("Text table '${textTable}' was not found", OdiseeException.UNPROCESSABLE)
            }
            setTextTableCellContent(xTextTable, row, column, content)
        }
    }

    /**
     * Set content of a cell in a TextTable; extend rows and columns if needed.
     */
    static void setTextTableCellContent(XTextTable textTable, String coord, Object content) {
        Profile.time "OOoTextTableCategory.setTextTableCellContent(textTable=$textTable, coord=$coord, content=$content)", {
            ensureTextTableCapacity(textTable, coord)
            use(UnoCategory) {
                XCell xCell = getTextTableCell(textTable, coord)
                if (xCell) {
                    XText xText = (XText) xCell.uno(XText)
                    xText.string = (content ?: '') as String
                }
            }
        }
    }

    /**
     * Publish a 2-dimensional array [rows][cols] as a TextTable.
     */
    static void setTextTableContent(XTextTable textTable, String[][] content, Integer startRow = 0, Integer startColumn = 0) {
        Profile.time "OOoTextTableCategory.setTextTableContent(textTable=$textTable, content=$content, startRow=$startRow, startColumn=$startColumn)", {
            // Go through every row
            0.upto content.length - 1, { row ->
                // ...and column
                0.upto content[row].length - 1, { col ->
                    // Set content of cell
                    setTextTableCellContent(textTable, row + startRow, col + startColumn, content[row][col])
                }
            }
        }
    }

    /**
     * Publish a map [coordinate: value] as a TextTable.
     */
    static void setTextTableContent(XTextTable textTable, Map content, Integer startRow = 0, Integer startColumn = 0) {
        Profile.time "OOoTextTableCategory.setTextTableContent(textTable=$textTable, content=$content, startRow=$startRow, startColumn=$startColumn)", {
            Map m = null
            content.each { k, v ->
                // Parse coordinate; does it have a leading dollar sign?
                m = k.contains(EXCLAMATION_MARK) || k.contains(DOLLAR_SIGN) ? Coordinate.parseCoordinate(k) : Coordinate.parseCoordinate("\$${k}")
                if (!m.containsKey('row') || !m.containsKey('column')) {
                    throw new OdiseeException('Could not parse row or column from coordinates')
                }
                // Set content of cell
                setTextTableCellContent(textTable, m.coord, v)
                // TODO Honor startRow, startColumn
                // textTable.setTextTableCellContent(m.row + startRow, m.column + startColumn, v)
            }
        }
    }

    /**
     * Get information about a table.
     */
    static Map getInfo(XTextTable textTable) {
        use(UnoCategory) {
            XNamed xNamed = (XNamed) textTable.uno(XNamed)
            [
                    name     : xNamed.name,
                    cellNames: textTable.cellNames //getCellNames()
            ]
        }
    }

    /**
     * Get content of a TextTable cell by using:
     * <pre>
     * use (OOoTextTableCategory) {
     *     odt["tablename!rowCol"]
     *}
     * </pre>
     */
    static Object get(XTextTable textTable, String name) {
        Profile.time "OOoTextTableCategory.get(textTable=$textTable, name=$name)", {
            Map m = Coordinate.parseCoordinate(name)
            getTextTableCellContent(textTable, m.coord)
        }
    }

    /**
     * Convenience method.
     * See #get(XTextTable, String).
     */
    static Object get(XComponent component, String name) {
        Profile.time "OOoTextTableCategory.get(component=$component, name=$name)", {
            Map m = Coordinate.parseCoordinate(name)
            XTextTable xTextTable = getTextTable(component, m.table as String)
            if (xTextTable == null) {
                throw new OdiseeException("Text table '${m.table ?: name}' was not found", OdiseeException.UNPROCESSABLE)
            }
            if (m.containsKey('coord')) {
                getTextTableCellContent(xTextTable, m.coord as String)
            } else {
                xTextTable
            }
        }
    }

    /**
     * <pre>
     * use (OOoTextTableCategory) {
     *     table["$row$col"] = "value"
     *     table["tablename"] = String[][], List or Map:
     *           [["A1", "A2"], ["B1", "B2"]]
     *           [A1: "a1", A2: "a2", B1: "b1", B2: "B2"]
     *}
     * </pre>
     */
    static void set(XTextTable textTable, String name, Object value) {
        Profile.time "OOoTextTableCategory.set(textTable=$textTable, name=$name, value=$value)", {
            if (textTable == null) {
                throw new OdiseeException("Text table '${name}' was not found", OdiseeException.UNPROCESSABLE)
            }
            Map m = Coordinate.parseCoordinate(name)
            switch (value) {
                case { it != null && it.getClass() in [Number, String, GString] || it instanceof Number || it instanceof CharSequence }:
                    if (m.rowIndex == null || m.columnIndex == null) {
                        throw new OdiseeException("Invalid table coordinate '${name}'", OdiseeException.UNPROCESSABLE)
                    }
                    setTextTableCellContent(textTable, m.rowIndex as Integer, m.columnIndex as Integer, value)
                    break
                case { it instanceof List || it instanceof String[][] }:
                    setTextTableContent(textTable, value as String[][])
                    break
                case { it instanceof Map }:
                    setTextTableContent(textTable, value as Map)
                    break
            }
        }
    }

    /**
     * Convenience method.
     * See #set(XTextTable, String, Object).
     */
    static void set(XComponent component, String name, Object value) {
        Profile.time "OOoTextTableCategory.set(component=$component, name=$name, value=$value)", {
            setInTables(WriterContainers.of(null, component).textTables(), name, value)
        }
    }

    /**
     * Set a cell or a table by a coordinate such as {@code Tabelle1!A4} in the text tables of a document.
     */
    static void setInTables(XNameAccess tables, String name, Object value) {
        Map m = Coordinate.parseCoordinate(name)
        String tableName = m.table as String
        XTextTable xTextTable = tableByName(tables, tableName)
        if (null != xTextTable) {
            set(xTextTable, name, value)
        } else {
            log.warning "Coordinate ${name} did not resolve to a table"
            throw new OdiseeException("Text table '${tableName ?: name}' was not found", OdiseeException.UNPROCESSABLE)
        }
    }

}
