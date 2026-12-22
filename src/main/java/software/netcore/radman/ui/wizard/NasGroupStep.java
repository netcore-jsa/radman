package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.value.ValueChangeMode;
import org.vaadin.artur.spring.dataprovider.SpringDataProviderBuilder;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.ui.component.ErrorMessage;
import software.netcore.radman.ui.component.wizard.WizardStep;
import software.netcore.radman.ui.support.RowClickSelection;

import java.util.ArrayList;
import java.util.List;

/**
 * @since v. 1.0.3
 */
class NasGroupStep extends WizardStep<NewEntityDto> {

    private final EntityCreationService creationService;
    private final Binder<NasGroupDto> binder = new BeanValidationBinder<>(NasGroupDto.class);
    private final Grid<NasDto> grid = new Grid<>(NasDto.class, false);
    private final ErrorMessage selectionError = new ErrorMessage();

    NasGroupStep(NasService nasService, EntityCreationService creationService) {
        super("Create NAS group");
        this.creationService = creationService;

        TextField groupName = new TextField("Group name");
        groupName.setValueChangeMode(ValueChangeMode.EAGER);
        groupName.setWidthFull();
        groupName.addValueChangeListener(event -> selectionError.clear());
        binder.bind(groupName, "groupName");

        grid.addColumns("nasName", "shortName", "description", "type");
        grid.getColumns().forEach(column -> column.setResizable(true));
        DataProvider<NasDto, Object> dataProvider = new SpringDataProviderBuilder<>(
                (pageable, filter) -> nasService.pageNasRecords(null, pageable),
                filter -> nasService.countNasRecords(null))
                .withDefaultSort("id", SortDirection.ASCENDING)
                .build();
        grid.setDataProvider(dataProvider);
        grid.setSelectionMode(Grid.SelectionMode.MULTI);
        RowClickSelection.enable(grid);
        grid.addSelectionListener(event -> selectionError.clear());
        grid.setHeight("300px");

        add(groupName, grid, selectionError);
    }

    @Override
    protected boolean isValid() {
        boolean hasName = binder.validate().isOk();
        boolean hasNas = !grid.getSelectedItems().isEmpty();
        if (!hasNas) {
            selectionError.show("At least one NAS is required");
        }
        return hasName && hasNas && hasOnlyNewNases();
    }

    private boolean hasOnlyNewNases() {
        List<String> duplicates = new ArrayList<>();
        for (NasGroupDto nasGroup : getNasGroups()) {
            try {
                creationService.checkNasGroup(nasGroup);
            } catch (DuplicityException e) {
                duplicates.add(e.getMessage());
            }
        }
        selectionError.show(String.join(", ", duplicates));
        return duplicates.isEmpty();
    }

    private List<NasGroupDto> getNasGroups() {
        List<NasGroupDto> nasGroups = new ArrayList<>();
        for (NasDto nas : grid.getSelectedItems()) {
            NasGroupDto nasGroup = new NasGroupDto();
            binder.writeBeanIfValid(nasGroup);
            nasGroup.setNasIpAddress(nas.getNasName());
            nasGroups.add(nasGroup);
        }
        return nasGroups;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        data.getNasGroups().addAll(getNasGroups());
    }

}
