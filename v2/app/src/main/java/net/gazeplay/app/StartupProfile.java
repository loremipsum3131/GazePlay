package net.gazeplay.app;

import net.gazeplay.core.settings.Profile;
import net.gazeplay.core.settings.Profiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Profile used at start-up, as v1 {@code GazePlayFxApp}: {@code --default-user} (which wins over {@code --user},
 * as in v1), else {@code --user <name>}, else the player chooses on the profile screen when there are named
 * profiles; with none, the default profile without asking. A profile folder that is a symbolic link is used as
 * in v1 (see {@link Profiles#named}).
 *
 * @param profile       the profile to use, empty when the player must choose
 * @param invalidUser   the {@code --user} name refused, or null
 * @param invalidReason why {@code invalidUser} was refused, or null
 */
record StartupProfile(Optional<Profile> profile, String invalidUser, Profiles.NameProblem invalidReason) {

    private static final Logger log = LoggerFactory.getLogger(StartupProfile.class);

    /** Whether the profile screen must be shown. */
    boolean ask() {
        return profile.isEmpty();
    }

    static StartupProfile resolve(Path home, String user, boolean defaultUser, List<Profile> profiles) {
        if (defaultUser) {
            return chosen(Profiles.defaultProfile(home));
        }
        if (user != null) {
            Optional<Profile> named = Profiles.named(home, user);
            if (named.isPresent()) {
                return new StartupProfile(named, null, null);
            }
            Profiles.NameProblem reason = Profiles.nameProblem(user).orElse(Profiles.NameProblem.CHARACTERS);
            log.warn("Profile name {} refused ({}): default profile", user, reason);
            return new StartupProfile(Optional.of(Profiles.defaultProfile(home)), user, reason);
        }
        if (profiles.isEmpty()) {
            return chosen(Profiles.defaultProfile(home));
        }
        return new StartupProfile(Optional.empty(), null, null);
    }

    private static StartupProfile chosen(Profile profile) {
        return new StartupProfile(Optional.of(profile), null, null);
    }
}
