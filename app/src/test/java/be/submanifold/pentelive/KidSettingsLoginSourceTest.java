package be.submanifold.pentelive;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** Source-level wiring guards: kid accounts button hidden for kids, login form never left disabled. */
public class KidSettingsLoginSourceTest {
    private static final String JAVA = "src/main/java/be/submanifold/pentelive/";

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void settingsHidesKidAccountsButtonForKids() throws IOException {
        assertTrue(read(JAVA + "SettingsActivity.java")
                .contains("findViewById(R.id.kidAccountsButton).setVisibility(PentePlayer.shouldTreatAsKid() ? View.GONE : View.VISIBLE)"));
    }

    @Test
    public void loginResumeNeverDisablesTheCredentialFields() throws IOException {
        String s = read(JAVA + "LoginActivity.java");
        assertFalse(s.contains("findViewById(R.id.email).setEnabled(false)"));
        assertFalse(s.contains("findViewById(R.id.password).setEnabled(false)"));
    }

    @Test
    public void wrongPasswordShowsAReadableMessage() throws IOException {
        assertTrue(read(JAVA + "LoginActivity.java")
                .contains("Toast.makeText(LoginActivity.this, R.string.error_incorrect_password"));
    }
}
