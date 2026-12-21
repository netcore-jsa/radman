package software.netcore.radman.browser.support;

import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Saves the page of a failed test to target/browser-failures.
 */
public class ScreenshotOnFailure implements AfterTestExecutionCallback {

    @Override
    public void afterTestExecution(ExtensionContext context) throws Exception {
        if (context.getExecutionException().isPresent()) {
            Path directory = Files.createDirectories(Paths.get("target", "browser-failures"));
            String name = context.getRequiredTestClass().getSimpleName() + "-"
                    + context.getRequiredTestMethod().getName() + "-" + context.getDisplayName();
            Files.write(directory.resolve(name.replaceAll("[^A-Za-z0-9]+", "-") + ".png"), Chrome.get().screenshot());
        }
    }

}
