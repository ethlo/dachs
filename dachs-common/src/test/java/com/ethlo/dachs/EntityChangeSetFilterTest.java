package com.ethlo.dachs;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

public class EntityChangeSetFilterTest
{
    @Test
    public void testFiltering()
    {
        final CollectingEntityChangeSetListener listener = new CollectingEntityChangeSetListener();
        final DefaultFilteredEntityChangeSetListener filter = new DefaultFilteredEntityChangeSetListener(listener,
                c -> c.getClass().getAnnotation(Deprecated.class) == null,
                ch -> ch.getKey().getAnnotation(Deprecated.class) == null
        );
        final MutableEntityDataChangeSet cs = new MutableEntityDataChangeSet();
        cs.getCreated().add(new EntityDataChangeImpl(123, new DeprecatedEntityClass(), Collections.singletonList(new PropertyChange<>("id", Integer.class, null, 123))));
        filter.preDataChanged(cs);

        // Neither the entity class nor the field carries @Deprecated, so nothing is filtered out
        assertThat(listener.getPreDataChangeSet().getCreated()).hasSize(1);
        assertThat(listener.getPreDataChangeSet().getCreated().iterator().next().getPropertyChange("id")).isPresent();
    }

    @Test
    public void testFilteringDoesNotModifyTheChangeSetPassedIn()
    {
        final CollectingEntityChangeSetListener listener = new CollectingEntityChangeSetListener();
        final DefaultFilteredEntityChangeSetListener filter = new DefaultFilteredEntityChangeSetListener(listener,
                e -> !(e instanceof DeprecatedEntityClass),
                ch -> !ch.getKey().getName().equals("secret")
        );

        final MutableEntityDataChangeSet cs = new MutableEntityDataChangeSet();
        cs.getCreated().add(new EntityDataChangeImpl(123, new DeprecatedEntityClass(), List.of(new PropertyChange<>("id", Integer.class, null, 123))));
        cs.getCreated().add(new EntityDataChangeImpl(456, new Kept(), List.of(
                new PropertyChange<>("id", Integer.class, null, 456),
                new PropertyChange<>("secret", String.class, null, "s3cr3t"))));

        filter.postDataChanged(cs);

        final EntityDataChangeSet filtered = listener.getPostDataChangeSet();
        assertThat(filtered.getCreated()).hasSize(1);
        final EntityDataChange kept = filtered.getCreated().iterator().next();
        assertThat(kept.getEntity()).isInstanceOf(Kept.class);
        assertThat(kept.getPropertyChange("secret")).isEmpty();
        assertThat(kept.getPropertyChange("id")).isPresent();

        // The original is untouched
        assertThat(cs.getCreated()).hasSize(2);
        final EntityDataChange original = cs.getCreated().stream().filter(c -> c.getEntity() instanceof Kept).findFirst().orElseThrow();
        assertThat(original.getPropertyChange("secret")).isPresent();
    }

    @Test
    public void testPropertyWithoutMatchingFieldIsKept()
    {
        final CollectingEntityChangeSetListener listener = new CollectingEntityChangeSetListener();
        final DefaultFilteredEntityChangeSetListener filter = new DefaultFilteredEntityChangeSetListener(listener,
                e -> true,
                ch -> !ch.getKey().getName().equals("secret")
        );

        // Like a property-access entity whose property is named differently from its backing field
        final MutableEntityDataChangeSet cs = new MutableEntityDataChangeSet();
        cs.getUpdated().add(new EntityDataChangeImpl(456, new Kept(), List.of(
                new PropertyChange<>("displayName", String.class, "old", "new"),
                new PropertyChange<>("secret", String.class, "a", "b"))));

        filter.postDataChanged(cs);

        final EntityDataChange filtered = listener.getPostDataChangeSet().getUpdated().iterator().next();
        assertThat(filtered.getPropertyChange("displayName")).isPresent();
        assertThat(filtered.getPropertyChange("secret")).isEmpty();
    }

    @SuppressWarnings("unused")
    private static class Kept
    {
        private int id = 456;
        private String secret = "s3cr3t";
    }

    @EntityListenerIgnore
    private class DeprecatedEntityClass
    {
        @SuppressWarnings("unused")
        private int id = 123;
    }
}
