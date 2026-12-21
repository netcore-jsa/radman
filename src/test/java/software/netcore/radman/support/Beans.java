package software.netcore.radman.support;

import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Modifier;
import java.util.Date;

/**
 * Helper for converter tests.
 */
public final class Beans {

    private Beans() {
    }

    /**
     * Creates a bean whose every field has a distinct value other than the default, so that a converter which forgets
     * or swaps a field is noticed.
     */
    public static <T> T filled(Class<T> type) {
        try {
            T bean = type.getDeclaredConstructor().newInstance();
            int[] counter = {0};
            ReflectionUtils.doWithFields(type, field -> {
                field.setAccessible(true);
                field.set(bean, valueFor(field.getType(), field.getName(), ++counter[0]));
            }, field -> !Modifier.isStatic(field.getModifiers()) && !field.isSynthetic());
            return bean;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object valueFor(Class<?> type, String name, int number) {
        if (type == String.class) {
            return name + "-" + number;
        }
        if (type == Integer.class || type == int.class) {
            return number;
        }
        if (type == Long.class) {
            return (long) number;
        }
        if (type == boolean.class) {
            return true;
        }
        if (type == Date.class) {
            return new Date(number);
        }
        if (type.isEnum()) {
            return type.getEnumConstants()[0];
        }
        throw new IllegalArgumentException("Add a value for fields of type " + type);
    }

}
