package com.human;

import org.apache.jmeter.samplers.SampleEvent;
import org.apache.jmeter.samplers.SampleListener;
import org.apache.jmeter.samplers.SampleResult;
import org.apache.jmeter.threads.JMeterContext;
import org.apache.jmeter.threads.JMeterContextService;
import org.apache.jorphan.collections.HashTree;
import org.apache.jorphan.collections.HashTreeTraverser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages JMeter SampleListener discovery and notification for a specific thread group.
 *
 * <p>This class handles the complex task of finding and caching JMeter listeners
 * that are associated with the current thread group, ensuring that dynamic HTTP requests
 * properly integrate with JMeter's reporting infrastructure.</p>
 *
 * <p>The manager discovers listeners by:</p>
 * <ul>
 *   <li>Accessing the JMeter test plan tree via reflection</li>
 *   <li>Finding the current thread group in the tree structure</li>
 *   <li>Collecting all SampleListener instances within that thread group</li>
 *   <li>Caching the listeners for efficient repeated notifications</li>
 * </ul>
 *
 * @author JMeter Dynamic HTTP Library
 * @version 1.0
 * @since 1.0
 */
public class JMeterListenerManager {
    private static final Logger log = LoggerFactory.getLogger(JMeterListenerManager.class);
    private final List<SampleListener> cachedListeners;
    private final boolean createSeparateSamples;
    private final String threadGroupName;
    private final JMeterContext context;

    /**
     * Creates a new JMeterListenerManager for the current JMeter context.
     *
     * @param createSeparateSamples whether to discover and cache listeners for sample notification
     */
    public JMeterListenerManager(boolean createSeparateSamples) {
        this.context = JMeterContextService.getContext();

        if (context != null && context.getThreadGroup() != null) {
            this.cachedListeners = createSeparateSamples ? initializeListeners(context) : Collections.emptyList();
            this.threadGroupName = context.getThreadGroup().getName();
        } else {
            this.cachedListeners = Collections.emptyList();
            this.threadGroupName = "Unknown";
        }

        this.createSeparateSamples = createSeparateSamples;
    }

    /**
     * Returns the cached JMeter context for this thread group.
     *
     * @return the JMeter context, or null if not available
     */
    public JMeterContext getContext() {
        return context;
    }

    private List<SampleListener> initializeListeners(JMeterContext context) {
        try {
            // Get current thread group
            if (context.getThreadGroup() == null) {
                log.warn("ThreadGroup is null, cannot cache listeners");
                return new ArrayList<>();
            }

            // Get test plan tree from engine
            Object engine = context.getEngine();
            if (engine == null) {
                log.warn("JMeter engine is null, cannot cache listeners");
                return new ArrayList<>();
            }

            Field testField = engine.getClass().getDeclaredField("test");
            testField.setAccessible(true);
            HashTree testPlanTree = (HashTree) testField.get(engine);

            List<SampleListener> listeners = new ArrayList<>();

            // Find the current thread group in the test plan tree
            HashTree threadGroupTree = findThreadGroupTree(testPlanTree, context.getThreadGroup());

            if (threadGroupTree != null) {
                // Collect listeners from the thread group and its children
                collectListenersFromTree(threadGroupTree, listeners);
            }

            return listeners;

        } catch (Exception e) {
            log.error("Failed to initialize listeners cache", e);
            return new ArrayList<>();
        }
    }

    /**
     * Finds the HashTree node for the specified thread group in the test plan tree.
     *
     * @param testPlanTree      the root test plan tree
     * @param targetThreadGroup the thread group to find
     * @return the HashTree containing the thread group's children, or null if not found
     */
    private HashTree findThreadGroupTree(HashTree testPlanTree, Object targetThreadGroup) {
        final HashTree[] result = new HashTree[1];

        HashTreeTraverser traverser = new HashTreeTraverser() {
            @Override
            public void addNode(Object node, HashTree subTree) {
                if (node == targetThreadGroup) {
                    result[0] = subTree;
                }
            }

            @Override
            public void subtractNode() {
                // Empty implementation
            }

            @Override
            public void processPath() {
                // Empty implementation
            }
        };

        testPlanTree.traverse(traverser);
        return result[0];
    }

    /**
     * Recursively collects all SampleListener instances from the given tree.
     *
     * @param tree      the HashTree to traverse
     * @param listeners the list to add discovered listeners to
     */
    private void collectListenersFromTree(HashTree tree, List<SampleListener> listeners) {
        HashTreeTraverser traverser = new HashTreeTraverser() {
            @Override
            public void addNode(Object node, HashTree subTree) {
                if (node instanceof SampleListener) {
                    listeners.add((SampleListener) node);
                }
            }

            @Override
            public void subtractNode() {
                // Empty implementation
            }

            @Override
            public void processPath() {
                // Empty implementation
            }
        };

        tree.traverse(traverser);
    }


    /**
     * Notifies all cached JMeter listeners about a sample result.
     *
     * <p>This method creates a SampleEvent and sends it to all discovered listeners
     * within the current thread group. Listeners typically include:</p>
     * <ul>
     *   <li>View Results Tree components</li>
     *   <li>Summary Report components</li>
     *   <li>Backend Listeners (InfluxDB, Graphite, etc.)</li>
     *   <li>Simple Data Writer components</li>
     * </ul>
     *
     * @param sampleResult the sample result to notify listeners about
     */
    public void notifyListeners(SampleResult sampleResult) {
        if (!createSeparateSamples || cachedListeners.isEmpty()) {
            return;
        }

        try {
            SampleEvent sampleEvent = new SampleEvent(sampleResult, threadGroupName);

            // Notify each cached listener
            for (SampleListener listener : cachedListeners) {
                try {
                    listener.sampleOccurred(sampleEvent);
                } catch (Exception e) {
                    log.warn("Failed to notify cached listener {}: {}",
                            listener.getClass().getSimpleName(), e.getMessage(), e);
                }
            }

        } catch (Exception e) {
            log.error("Failed to notify JMeter listeners", e);
        }
    }
}