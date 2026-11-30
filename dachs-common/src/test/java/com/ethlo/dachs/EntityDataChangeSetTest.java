package com.ethlo.dachs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

public class EntityDataChangeSetTest
{
    private final EntityDataChange change = new EntityDataChangeImpl(1, new Object(), List.of(new PropertyChange<>("name", String.class, null, "a")));

    @Test
    public void ofCopiesAndCannotBeModified()
    {
        final List<EntityDataChange> created = new ArrayList<>(List.of(change));
        final EntityDataChangeSet cs = EntityDataChangeSet.of(created, List.of(), List.of());
        created.clear();

        assertThat(cs.getCreated()).containsExactly(change);
        assertThat(cs.isEmpty()).isFalse();
        assertThatThrownBy(() -> cs.getCreated().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> cs.getUpdated().add(change)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> cs.getDeleted().add(change)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    public void copyOfDetachesFromMutableChangeSet()
    {
        final MutableEntityDataChangeSet mutable = new MutableEntityDataChangeSet();
        mutable.getUpdated().add(change);
        final EntityDataChangeSet copy = EntityDataChangeSet.copyOf(mutable);
        mutable.getUpdated().clear();

        assertThat(copy.getUpdated()).containsExactly(change);
        assertThat(EntityDataChangeSet.copyOf(copy)).isSameAs(copy);
        assertThat(mutable.toUnmodifiable()).isEqualTo(EntityDataChangeSet.empty());
    }

    @Test
    public void emptyIsEmpty()
    {
        assertThat(EntityDataChangeSet.empty().isEmpty()).isTrue();
    }

    @Test
    public void entityDataChangeIsImmutable()
    {
        final List<PropertyChange<?>> props = new ArrayList<>(change.getPropertyChanges());
        final EntityDataChangeImpl impl = new EntityDataChangeImpl(2, new Object(), props);
        props.clear();

        assertThat(impl.getPropertyChanges()).hasSize(1);
        assertThatThrownBy(() -> impl.getPropertyChanges().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
