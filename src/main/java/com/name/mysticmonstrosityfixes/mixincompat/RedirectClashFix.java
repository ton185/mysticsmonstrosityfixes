package com.name.mysticmonstrosityfixes.mixincompat;

import com.mojang.logging.LogUtils;
import com.name.mysticmonstrosityfixes.MysticMixinConfig;
import com.name.mysticmonstrosityfixes.mixin.MixinConfigAccess;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Startup helper for a known {@code @Redirect} clash between two or more mod mixins. A fix declares
 * the partner mixins and the redirect it wants to take over; this class handles the option check,
 * mixin discovery, retry and synchronization state, and defensive detaching of only the matching
 * annotations. The bridge mixin still owns the combined runtime behavior and must check
 * {@link #isConflictPresent()} before applying.
 * <p>
 * Nothing here runs at runtime or scans unrelated mixins. It inspects only the declared partner
 * mixins and their known mixin config, and stays silent on the normal success path.
 */
public final class RedirectClashFix {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final String option;
    private final String description;
    private final List<Participant> participants;
    private final boolean[] detached;
    private volatile boolean resolved;
    private volatile String[] mixinNames;
    private volatile boolean installed;
    private volatile boolean warned;

    private RedirectClashFix(String option, String description, List<Participant> participants) {
        this.option = option;
        this.description = description;
        this.participants = List.copyOf(participants);
        this.detached = new boolean[participants.size()];
    }

    public static Builder builder(String option, String description) {
        return new Builder(option, description);
    }

    /**
     * Returns true only when every declared partner mixin is present and still contains the expected
     * redirect. A successful match is cached, so the plugin can call this for gating without
     * rescanning; a missing partner is retried on later calls, because Mixin prepares configs in
     * sequence and partner resources may not have been visible yet.
     */
    public boolean isConflictPresent() {
        if (resolved) {
            return mixinNames != null;
        }
        return resolve();
    }

    private synchronized boolean resolve() {
        if (resolved) {
            return mixinNames != null;
        }
        try {
            String[] names = new String[participants.size()];
            for (int i = 0; i < participants.size(); i++) {
                Participant participant = participants.get(i);
                String name = RedirectConflictSupport.findMixinName(
                        participant.mixinClassName(), participant.configName(), participant.redirectMatcher());
                if (name == null) {
                    mixinNames = null;
                    return false;
                }
                names[i] = name;
            }
            mixinNames = names;
            resolved = true;
            return true;
        } catch (Throwable throwable) {
            mixinNames = null;
            warn("Could not inspect the mixins for the " + description + " redirect bridge; will retry", throwable);
            return false;
        }
    }

    /**
     * Checks the fix's config option and, when both sides of the clash are installed, detaches the
     * matching redirect annotations from the prepared partner mixins. Safe to call more than once;
     * an unavailable MixinInfo simply leaves the bridge uninstalled until a later retry.
     */
    public boolean installIfEnabled() {
        try {
            if (!MysticMixinConfig.isEnabled(option)) {
                return false;
            }
            return install();
        } catch (Throwable throwable) {
            warn("Could not prepare the " + description + " redirect bridge; skipping it", throwable);
            return false;
        }
    }

    private synchronized boolean install() {
        if (installed) {
            return true;
        }
        if (!isConflictPresent()) {
            return false;
        }
        String[] names = mixinNames;
        Object[] infos = new Object[names.length];
        ClassNode[] nodes = new ClassNode[names.length];
        for (int i = 0; i < names.length; i++) {
            if (detached[i]) {
                continue;
            }
            Participant participant = participants.get(i);
            infos[i] = MixinConfigAccess.findMixin(names[i]);
            nodes[i] = infos[i] == null ? null : MixinConfigAccess.classNode(infos[i]);
            if (nodes[i] == null || !RedirectConflictSupport.hasRedirect(nodes[i], participant.redirectMatcher())) {
                LOGGER.debug("The {} redirect bridge is not ready to detach {} from {} yet; will retry",
                        description, participant.label(), names[i]);
                return false;
            }
        }
        for (int i = 0; i < names.length; i++) {
            if (detached[i]) {
                continue;
            }
            Participant participant = participants.get(i);
            if (!RedirectConflictSupport.removeRedirects(infos[i], participant.redirectMatcher())) {
                LOGGER.debug("Could not detach {}'s redirect from {} for the {} bridge; will retry",
                        participant.label(), names[i], description);
                return false;
            }
            detached[i] = true;
        }
        installed = true;
        return true;
    }

    private void warn(String message, Throwable throwable) {
        if (!warned) {
            warned = true;
            if (throwable == null) {
                LOGGER.warn(message);
            } else {
                LOGGER.warn(message, throwable);
            }
        }
    }

    private record Participant(
            String label,
            String mixinClassName,
            String configName,
            Predicate<RedirectConflictSupport.RedirectCall> redirectMatcher
    ) {
    }

    public static final class Builder {
        private final String option;
        private final String description;
        private final List<Participant> participants = new ArrayList<>();

        private Builder(String option, String description) {
            this.option = Objects.requireNonNull(option, "option");
            this.description = Objects.requireNonNull(description, "description");
        }

        public Builder participant(
                String label,
                String mixinClassName,
                String configName,
                Predicate<RedirectConflictSupport.RedirectCall> redirectMatcher
        ) {
            participants.add(new Participant(
                    Objects.requireNonNull(label, "label"),
                    Objects.requireNonNull(mixinClassName, "mixinClassName"),
                    configName,
                    Objects.requireNonNull(redirectMatcher, "redirectMatcher")));
            return this;
        }

        public Builder participant(
                String label,
                String mixinClassName,
                Predicate<RedirectConflictSupport.RedirectCall> redirectMatcher
        ) {
            return participant(label, mixinClassName, null, redirectMatcher);
        }

        public RedirectClashFix build() {
            if (participants.size() < 2) {
                throw new IllegalArgumentException("A redirect clash requires at least two partner mixins");
            }
            return new RedirectClashFix(option, description, participants);
        }
    }
}
