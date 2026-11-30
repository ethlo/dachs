package com.ethlo.dachs.eclipselink;

import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.sessions.Session;
import org.eclipse.persistence.sessions.SessionCustomizer;

/**
 * Installs a {@link EclipseLinkToSpringContextBridge} for the session's entity descriptors. Each session gets its
 * own bridge, which forwards to the handler registered for that session.
 */
public class DachsSessionCustomizer implements SessionCustomizer
{
    @Override
    public void customize(Session session)
    {
        final EclipseLinkToSpringContextBridge bridge = new EclipseLinkToSpringContextBridge(session);
        for (ClassDescriptor descriptor : session.getDescriptors().values())
        {
            descriptor.getDescriptorEventManager().addEntityListenerEventListener(bridge);
        }
    }
}
