package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.function.ValueProvider;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * A table of what was entered in a step, empty at first. The buttons are above it; the last one removes the selected
 * row.
 *
 * @since v. 1.0.3
 */
class EntryTable<T> extends Div {

    @Getter
    private final List<T> rows = new ArrayList<>();
    private final Grid<T> grid = new Grid<>();
    private final HorizontalLayout buttons = new HorizontalLayout();

    EntryTable(String removeCaption) {
        Button remove = new Button(removeCaption, event -> grid.asSingleSelect().getOptionalValue().ifPresent(row -> {
            grid.deselectAll();
            rows.remove(row);
            grid.getDataProvider().refreshAll();
        }));
        remove.setEnabled(false);
        grid.asSingleSelect().addValueChangeListener(event -> remove.setEnabled(event.getValue() != null));
        grid.setItems(rows);
        grid.setHeight("170px");

        buttons.add(remove);
        setWidthFull();
        add(buttons, grid);
    }

    void addButton(String caption, Runnable action) {
        buttons.addComponentAtIndex(buttons.getComponentCount() - 1, new Button(caption, event -> action.run()));
    }

    void addColumn(String header, ValueProvider<T, String> value) {
        grid.addColumn(value).setHeader(header).setResizable(true);
    }

    void addRow(T row) {
        rows.add(row);
        grid.getDataProvider().refreshAll();
    }

}
