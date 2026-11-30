package io.jenkins.plugins.analysis.core.model;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Run;
import java.util.Collection;
import java.util.List;
import jenkins.model.Tab;
import jenkins.model.TransientActionFactory;

/**
 * Adds a Warnings tab to the run page.
 *
 * <p>
 * The transient tabs and their widgets on the run page are shown in the order of the extensions, highest ordinal
 * first. The ordinal of the Warnings tab is lower than the ordinal of the coverage tab, so the Warnings tab is shown
 * after the coverage tab (as in the build history).
 * </p>
 */
@Extension(ordinal = -30)
public class RunTabFactory extends TransientActionFactory<Run<?, ?>> {
    @Override
    @SuppressWarnings("unchecked")
    public Class<Run<?, ?>> type() {
        return (Class) Run.class;
    }

    @NonNull
    @Override
    public Collection<? extends Tab> createFor(@NonNull final Run<?, ?> target) {
        return List.of(new RunTab(target));
    }
}
