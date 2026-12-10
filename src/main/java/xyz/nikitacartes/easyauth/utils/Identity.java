package xyz.nikitacartes.easyauth.utils;

import static xyz.nikitacartes.easyauth.EasyAuth.config;
import static xyz.nikitacartes.easyauth.EasyAuth.extendedConfig;

public class Identity {
    /**
     * Whether premium and offline players with the same name are two separate identities,
     * decided per connection instead of by the per-name {@code online_account} flag.
     * Needs premium auto login (the stored password belongs to the offline identity)
     * and is meaningless if premium players are forced to offline uuids.
     */
    public static boolean isSeparated() {
        return extendedConfig.separatePremiumAndOfflineIdentities && config.premiumAutoLogin && !extendedConfig.forcedOfflineUuid;
    }
}
