package com.ethlo.dachs.test.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.core.Ordered;

import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.EntityDataChangeSet;

/**
 * Records every change set it receives, in order, so tests can check exactly what was published and when.
 * Runs after the other test listeners.
 */
public class RecordingEntityChangeSetListener implements EntityChangeSetListener, Ordered
{
    private final List<EntityDataChangeSet> pre = new CopyOnWriteArrayList<>();
    private final List<EntityDataChangeSet> post = new CopyOnWriteArrayList<>();

    @Override
    public void preDataChanged(EntityDataChangeSet changeset)
    {
        pre.add(changeset);
    }

    @Override
    public void postDataChanged(EntityDataChangeSet changeset)
    {
        post.add(changeset);
    }

    public List<EntityDataChangeSet> getPre()
    {
        return pre;
    }

    public List<EntityDataChangeSet> getPost()
    {
        return post;
    }

    public void clear()
    {
        pre.clear();
        post.clear();
    }

    @Override
    public int getOrder()
    {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
