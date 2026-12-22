package software.netcore.radman.ui.support;

import com.vaadin.flow.component.grid.Grid;

/**
 * Lets a click anywhere in a row of a grid with multi-selection select or unselect the row.
 * <p>
 * The click is handled in the browser and takes the same way to the server as a click on the checkbox of the row, so
 * the page does not wait for the server, and quick clicks all count.
 *
 * @since v. 1.1.0
 */
public final class RowClickSelection {

    // Waits for a grid that is not set up yet. Not toggled: header, the checkbox and other controls, which react
    // themselves, the end of a drag, by which text is marked, and a row that is still loading, as it looks empty but
    // holds the item that it showed before. A click made by a script or the keyboard has no "detail" and no position.
    private static final String SCRIPT = "const grid = $0;"
            + "const install = () => {"
            + "  if (!grid.$) { setTimeout(install, 10); return; }"
            + "  if (grid.rowClickSelection) { return; }"
            + "  grid.rowClickSelection = true;"
            + "  const style = document.createElement('style');"
            + "  style.textContent = \"#items [part~='body-cell'], #items ::slotted(vaadin-grid-cell-content)"
            + " { cursor: pointer; }\";"
            + "  grid.shadowRoot.appendChild(style);"
            + "  let down;"
            + "  grid.addEventListener('mousedown', e => down = e);"
            + "  grid.addEventListener('click', e => {"
            + "    const path = e.composedPath();"
            + "    const cell = path.find(n => n.getAttribute && /body-cell/.test(n.getAttribute('part')));"
            + "    if (!cell || e.defaultPrevented) { return; }"
            + "    const controls = 'vaadin-checkbox, vaadin-button, vaadin-text-field, a[href], button, input,'"
            + "        + ' select, textarea, label';"
            + "    if (path.slice(0, path.indexOf(cell)).some(n => n.matches && n.matches(controls))) { return; }"
            + "    if (e.detail && down && Math.hypot(e.clientX - down.clientX, e.clientY - down.clientY) > 4) {"
            + "      return;"
            + "    }"
            + "    const row = cell.parentElement;"
            + "    const item = row._item;"
            + "    if (row.hasAttribute('loading') || !item || !item.key) { return; }"
            + "    if (grid._isSelected(item)) {"
            + "      grid.$connector.doDeselection(item, true);"
            + "    } else {"
            + "      grid.$connector.doSelection(item, true);"
            + "    }"
            + "  });"
            + "};"
            + "if (grid) { install(); }";

    private RowClickSelection() {
    }

    /**
     * @param grid grid in multi-selection mode, which is visible when it is attached to the page
     */
    public static <T> void enable(Grid<T> grid) {
        // the element in the browser is a new one after each attach
        grid.addAttachListener(event -> addClickListener(grid));
        if (grid.getUI().isPresent()) {
            addClickListener(grid);
        }
    }

    private static void addClickListener(Grid<?> grid) {
        grid.getUI().ifPresent(ui -> ui.getPage().executeJavaScript(SCRIPT, grid.getElement()));
    }

}
