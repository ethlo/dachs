package com.ethlo.dachs.eclipselink;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import org.eclipse.persistence.descriptors.DescriptorEvent;
import org.eclipse.persistence.descriptors.DescriptorEventAdapter;
import org.eclipse.persistence.sessions.Session;

/**
 * Forwards EclipseLink descriptor events to the {@link EclipseLinkEntityEventListener} of the persistence unit the
 * events belong to.
 * <p>
 * {@link DachsSessionCustomizer} creates one bridge per EclipseLink session. The Spring side registers its handler
 * for that session with {@link #setEntityChangeListener(Session, EclipseLinkEntityEventListener)}, so several
 * persistence units or application contexts in one JVM each get their own events.
 */
public class EclipseLinkToSpringContextBridge extends DescriptorEventAdapter
{
    private static final Map<Session, EclipseLinkEntityEventListener> handlers = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile EclipseLinkEntityEventListener defaultHandler;

    private final Session session;

    /**
     * Creates a bridge that only uses the handler set with {@link #setEntityChangeListener(EclipseLinkEntityEventListener)}.
     *
     * @deprecated use {@link #EclipseLinkToSpringContextBridge(Session)}
     */
    @Deprecated
    public EclipseLinkToSpringContextBridge()
    {
        this(null);
    }

    public EclipseLinkToSpringContextBridge(Session session)
    {
        this.session = session;
    }

    /**
     * Registers the handler for the events of one EclipseLink session (persistence unit).
     *
     * @param session The server session, as passed to {@link DachsSessionCustomizer}
     * @param handler The handler
     */
    public static void setEntityChangeListener(Session session, EclipseLinkEntityEventListener handler)
    {
        handlers.put(session, handler);
    }

    /**
     * Registers a handler for every session that has no handler of its own.
     *
     * @deprecated a JVM-wide handler mixes up the events of several persistence units or application contexts; use
     * {@link #setEntityChangeListener(Session, EclipseLinkEntityEventListener)}
     */
    @Deprecated
    public static void setEntityChangeListener(EclipseLinkEntityEventListener handler)
    {
        EclipseLinkToSpringContextBridge.defaultHandler = handler;
    }

    private EclipseLinkEntityEventListener handler()
    {
        final EclipseLinkEntityEventListener handler = session != null ? handlers.get(session) : null;
        if (handler != null)
        {
            return handler;
        }
        if (defaultHandler != null)
        {
            return defaultHandler;
        }
        throw new IllegalStateException("Dachs: no entity event handler is registered for EclipseLink session "
                + (session != null ? "'" + session.getName() + "'" : "(unknown)")
                + ". Is DachsEclipselinkAutoConfiguration active for this persistence unit?");
    }

    @Override
    public void postDelete(DescriptorEvent event)
    {
        handler().postRemoveEvent(event);
    }

    @Override
    public void postInsert(DescriptorEvent event)
    {
        handler().postPersistEvent(event);
    }

    @Override
    public void postUpdate(DescriptorEvent event)
    {
        handler().postUpdateEvent(event);
    }

    @Override
    public void prePersist(DescriptorEvent event)
    {
        handler().prePersistEvent(event);
    }

    @Override
    public void preDelete(DescriptorEvent event)
    {
        handler().preRemoveEvent(event);
    }

    @Override
    public void preUpdate(DescriptorEvent event)
    {
        handler().preUpdateEvent(event);
    }
}
