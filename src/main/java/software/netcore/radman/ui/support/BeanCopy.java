package software.netcore.radman.ui.support;

import org.springframework.beans.BeanUtils;

/**
 * Keeps the item that is selected in a grid apart from the one that is being edited. A binder writes each valid input to
 * its bean at once, so an edit dialog works on a copy, and the selected item changes only after the copy was saved.
 *
 * @since v. 1.0.3
 */
public final class BeanCopy {

    private BeanCopy() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T of(T bean) {
        T copy = (T) BeanUtils.instantiateClass(bean.getClass());
        copy(bean, copy);
        return copy;
    }

    public static <T> void copy(T source, T target) {
        BeanUtils.copyProperties(source, target);
    }

}
