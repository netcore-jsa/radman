package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.value.ValueChangeMode;
import org.vaadin.artur.spring.dataprovider.SpringDataProviderBuilder;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.ui.component.ErrorMessage;
import software.netcore.radman.ui.component.wizard.WizardStep;

/**
 * @since v. 1.0.3
 */
class NasGroupStep extends WizardStep<NewEntityDto> {

    private final Binder<NasGroupDto> binder = new BeanValidationBinder<>(NasGroupDto.class);
    private final Grid<NasDto> grid = new Grid<>(NasDto.class, false);
    private final ErrorMessage nothingSelected = new ErrorMessage();

    NasGroupStep(NasService nasService) {
        super("Create NAS group");

        TextField groupName = new TextField("Group name");
        groupName.setValueChangeMode(ValueChangeMode.EAGER);
        groupName.setWidthFull();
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
        grid.addSelectionListener(event -> nothingSelected.clear());
        grid.setHeight("300px");

        add(groupName, grid, nothingSelected);
    }

    @Override
    protected boolean isValid() {
        boolean hasName = binder.validate().isOk();
        boolean hasNas = !grid.getSelectedItems().isEmpty();
        if (!hasNas) {
            nothingSelected.show("At least one NAS is required");
        }
        return hasName && hasNas;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        for (NasDto nas : grid.getSelectedItems()) {
            NasGroupDto nasGroup = new NasGroupDto();
            binder.writeBeanIfValid(nasGroup);
            nasGroup.setNasIpAddress(nas.getNasName());
            data.getNasGroups().add(nasGroup);
        }
    }

}
