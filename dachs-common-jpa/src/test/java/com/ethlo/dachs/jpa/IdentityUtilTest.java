package com.ethlo.dachs.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.ethlo.dachs.EntityDataChange;
import com.ethlo.dachs.EntityDataChangeImpl;
import com.ethlo.dachs.PropertyChange;

class IdentityUtilTest
{
    // No entities are involved, so the persistence unit is never consulted
    private final IdentityUtil identityUtil = new IdentityUtil(null);

    @Test
    void nullCollectionElementsAndMapValuesAreKept()
    {
        final List<String> list = new ArrayList<>(Arrays.asList("a", null));
        final Map<String, String> map = new HashMap<>();
        map.put("k", null);

        final EntityDataChange change = new EntityDataChangeImpl(1L, new Object(), List.of(
                new PropertyChange<>("list", List.class, null, list),
                new PropertyChange<>("map", Map.class, null, map)));

        final EntityDataChange result = identityUtil.toIndentityReferences(List.of(change)).iterator().next();

        final Object newList = result.getPropertyChange("list").orElseThrow().getNewValue();
        assertThat(newList).isEqualTo(Arrays.asList("a", null));
        final Object newMap = result.getPropertyChange("map").orElseThrow().getNewValue();
        assertThat(newMap).isEqualTo(map);
    }
}
