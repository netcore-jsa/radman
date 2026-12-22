package software.netcore.radman.ui.support;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/**
 * Page request for a Vaadin data provider. A data provider is asked for a number of items from an offset, which need not
 * be a multiple of that number: a combo box with 123 items asks for the last 23 from offset 100. Such a range has no page
 * number.
 *
 * @since v. 1.0.3
 */
public class OffsetPageRequest extends PageRequest {

    private static final long serialVersionUID = -5371824649713563262L;

    private final int offset;

    public OffsetPageRequest(int offset, int limit, Sort sort) {
        super(offset / limit, limit, sort);
        this.offset = offset;
    }

    @Override
    public long getOffset() {
        return offset;
    }

}
