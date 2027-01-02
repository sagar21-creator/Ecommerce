package com.example.shop.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * R-19: a public (https) address without the "prod" profile would run with the sample data and cookies that are not
 * marked secure. The server refuses to start that way. Running with "google" alone on a local address is allowed for testing.
 */
@Component
public class ProfileGuard implements org.springframework.boot.ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ProfileGuard.class);
    private final Environment env;

    public ProfileGuard(Environment env) {
        this.env = env;
    }

    /** Returns a reason to stop, or null when the setup is safe. */
    public static String problem(Environment env) {
        boolean prod = env.acceptsProfiles(Profiles.of("prod"));
        String url = env.getProperty("app.url", "");
        boolean codespace = url.toLowerCase().matches("https://[a-z0-9-]+\\.app\\.github\\.dev(/.*)?");   // the developer's own Codespace
        if (!prod && !codespace && url.toLowerCase().startsWith("https://")) {
            return "APP_URL is " + url + " (a public address) but the 'prod' profile is not active. Start with SPRING_PROFILES_ACTIVE=prod "
                    + "(or prod,google) so sample data is off and cookies are secure.";
        }
        return null;
    }

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        var p = problem(env);
        if (p != null) throw new IllegalStateException(p);
        if (!env.acceptsProfiles(Profiles.of("prod")) && env.acceptsProfiles(Profiles.of("google"))) {
            log.warn("The 'google' profile is on without 'prod': sample data is loaded and cookies are not secure. Use this for local testing only.");
        }
    }
}
