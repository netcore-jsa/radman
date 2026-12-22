package software.netcore.radman.ui.view.nas.widget;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import lombok.extern.slf4j.Slf4j;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.ui.UpdateListener;
import software.netcore.radman.ui.component.ConfirmationDialog;
import software.netcore.radman.ui.support.BeanCopy;
import software.netcore.radman.ui.support.SaveFailure;

import java.util.Objects;

@Slf4j
public class NasEditDialog extends Dialog {

    private static final String TITLE = "Edit NAS";

    private final NasService nasService;
    private final UpdateListener<NasDto> updateListener;
    private final Runnable deletedListener;
    private final ConfirmationDialog confirmationDialog;
    private final NasForm nasForm;

    private String originNasName;
    private NasDto original;

    public NasEditDialog(NasService nasService,
                         UpdateListener<NasDto> updateListener,
                         Runnable deletedListener) {
        this.nasService = nasService;
        this.updateListener = updateListener;
        this.deletedListener = deletedListener;

        nasForm = new NasForm();

        HorizontalLayout controlsLayout = new HorizontalLayout();
        controlsLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        controlsLayout.add(new Button("Cancel", event -> setOpened(false)));
        controlsLayout.add(getConfirmBtn());
        controlsLayout.setWidthFull();

        add(new H3(TITLE));
        add(nasForm);
        add(new Hr());
        add(controlsLayout);

        confirmationDialog = new ConfirmationDialog();
        confirmationDialog.setTitle("Confirm NAS change");
    }

    Button getConfirmBtn() {
        return new Button("Save", event -> {
            if (nasForm.isValid()) {
                try {
                    NasDto dto = nasForm.getBean();
                    if (!Objects.equals(dto.getNasName(), originNasName)
                            && nasService.existsNasGroupWithIpAddress(originNasName)) {
                        confirmationDialog.setDescription(String.format("NAS '%s' found in a NAS group - " +
                                "do not forget to update NAS group configuration. " +
                                "Are you sure you want to change this NAS?", originNasName));
                        confirmationDialog.setConfirmListener(() -> {
                            confirmationDialog.setOpened(false);
                            try {
                                saveNas(dto);
                            } catch (Exception e) {
                                log.warn("Failed to update NAS. Reason = '{}'", e.getMessage());
                                SaveFailure.show(e, this::onDeleted);
                            }
                        });
                        confirmationDialog.setOpened(true);
                    } else {
                        saveNas(dto);
                    }
                    setOpened(false);
                } catch (Exception e) {
                    log.warn("Failed to update NAS. Reason = '{}'", e.getMessage());
                    SaveFailure.show(e, this::onDeleted);
                }
            }
        });
    }

    public void editNas(NasDto dto) {
        setOpened(true);
        originNasName = dto.getNasName();
        original = dto;
        nasForm.setBean(BeanCopy.of(dto));
    }

    private void onDeleted() {
        setOpened(false);
        deletedListener.run();
    }

    private void saveNas(NasDto dto) throws NotFoundException {
        dto = nasService.updateNas(dto);
        BeanCopy.copy(dto, original);
        updateListener.onUpdated(this, original);
    }

}
