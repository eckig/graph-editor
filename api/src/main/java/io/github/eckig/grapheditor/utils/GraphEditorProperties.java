/*
 * Copyright (C) 2005 - 2014 by TESIS DYNAware GmbH
 */
package io.github.eckig.grapheditor.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.ResourceBundle;

import io.github.eckig.grapheditor.EditorElement;
import io.github.eckig.grapheditor.impl.GraphEventManagerImpl;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableMap;
import javafx.event.Event;


/**
 * General properties for the graph editor.
 *
 * <p>
 * For example, should the editor have 'bounds', or should objects be draggable outside the editor area?
 * </p>
 *
 * <p>
 * If a bound is <b>active</b>, objects that are dragged or resized in the editor should stop when they hit the edge,
 * and the editor region will not try to grow in size. Otherwise it will grow up to its max size.
 * </p>
 *
 * <p>
 * Also stores properties for whether the grid is visible and/or snap-to-grid is on.
 * </p>
 */
public class GraphEditorProperties implements GraphEventManager
{

    /**
     * The default max width of the editor region, set on startup.
     */
    public static final double DEFAULT_MAX_WIDTH = Double.MAX_VALUE;
    /**
     * The default max height of the editor region, set on startup.
     */
    public static final double DEFAULT_MAX_HEIGHT = Double.MAX_VALUE;

    /**
     * The default min width of the editor region, set on startup.
     */
    public static final double DEFAULT_MIN_WIDTH = 1000;
    /**
     * The default min height of the editor region, set on startup.
     */
    public static final double DEFAULT_MIN_HEIGHT = 1000;

    public static final double DEFAULT_BOUND_VALUE = 15;
    public static final double DEFAULT_GRID_SPACING = 12;

    private static final String DEFAULT_BUNDLE = "io.github.eckig.grapheditor.messages"; //$NON-NLS-1$

    /** immutable, shared fallback for every key an application does not translate */
    private static final ResourceBundle DEFAULT_RESOURCES = loadDefaultResources();

    private ResourceBundle resources;

    // The distance from the editor edge at which the objects should stop when dragged / resized.
    private double northBoundValue = DEFAULT_BOUND_VALUE;
    private double southBoundValue = DEFAULT_BOUND_VALUE;
    private double eastBoundValue = DEFAULT_BOUND_VALUE;
    private double westBoundValue = DEFAULT_BOUND_VALUE;

    // Off by default.
    private final BooleanProperty gridVisible = new SimpleBooleanProperty(this, "gridVisible"); //$NON-NLS-1$
    private final BooleanProperty snapToGrid = new SimpleBooleanProperty(this, "snapToGrid"); //$NON-NLS-1$
    private final DoubleProperty gridSpacing = new SimpleDoubleProperty(this, "gridSpacing", DEFAULT_GRID_SPACING); //$NON-NLS-1$

    private final Map<EditorElement, BooleanProperty> readOnly = new EnumMap<>(EditorElement.class);

    private final ObservableMap<String, String> customProperties = FXCollections.observableHashMap();

    private final GraphEventManager eventManager = new GraphEventManagerImpl();

    /**
     * Creates a new editor properties instance containing a set of default
     * properties.
     */
    public GraphEditorProperties()
    {
    }

    /**
     * Copy constructor.
     *
     * <p>
     * Creates a new editor properties instance with all values copied over from
     * an existing instance.
     * </p>
     *
     * @param editorProperties
     *         an existing {@link GraphEditorProperties} instance
     */
    public GraphEditorProperties(final GraphEditorProperties editorProperties)
    {
        northBoundValue = editorProperties.getNorthBoundValue();
        southBoundValue = editorProperties.getSouthBoundValue();
        eastBoundValue = editorProperties.getEastBoundValue();
        westBoundValue = editorProperties.getWestBoundValue();

        gridVisible.set(editorProperties.isGridVisible());
        snapToGrid.set(editorProperties.isSnapToGridOn());
        gridSpacing.set(editorProperties.getGridSpacing());

        for (final Map.Entry<EditorElement, BooleanProperty> entry : editorProperties.readOnly.entrySet())
        {
            readOnly.computeIfAbsent(entry.getKey(), _ -> new SimpleBooleanProperty()).set(entry.getValue().get());
        }

        customProperties.putAll(editorProperties.getCustomProperties());
        resources = editorProperties.resources;
    }

    /**
     * Gets the value of the north bound.
     *
     * @return the value of the north bound
     */
    public double getNorthBoundValue()
    {
        return northBoundValue;
    }

    /**
     * Sets the value of the north bound.
     *
     * @param pNorthBoundValue
     *         the value of the north bound
     */
    public void setNorthBoundValue(final double pNorthBoundValue)
    {
        northBoundValue = pNorthBoundValue;
    }

    /**
     * Gets the value of the south bound.
     *
     * @return the value of the south bound
     */
    public double getSouthBoundValue()
    {
        return southBoundValue;
    }

    /**
     * Sets the value of the south bound.
     *
     * @param pSouthBoundValue
     *         the value of the south bound
     */
    public void setSouthBoundValue(final double pSouthBoundValue)
    {
        southBoundValue = pSouthBoundValue;
    }

    /**
     * Gets the value of the east bound.
     *
     * @return the value of the east bound
     */
    public double getEastBoundValue()
    {
        return eastBoundValue;
    }

    /**
     * Sets the value of the east bound.
     *
     * @param pEastBoundValue
     *         the value of the east bound
     */
    public void setEastBoundValue(final double pEastBoundValue)
    {
        eastBoundValue = pEastBoundValue;
    }

    /**
     * Gets the value of the west bound.
     *
     * @return the value of the west bound
     */
    public double getWestBoundValue()
    {
        return westBoundValue;
    }

    /**
     * Sets the value of the west bound.
     *
     * @param pWestBoundValue
     *         the value of the west bound
     */
    public void setWestBoundValue(final double pWestBoundValue)
    {
        westBoundValue = pWestBoundValue;
    }

    /**
     * Checks if the background grid is visible.
     *
     * @return {@code true} if the background grid is visible, {@code false} if
     *         not
     */
    public boolean isGridVisible()
    {
        return gridVisible.get();
    }

    /**
     * Sets whether the background grid should be visible or not.
     *
     * @param pGridVisible
     *            {@code true} if the background grid should be visible,
     *            {@code false} if not
     */
    public void setGridVisible(final boolean pGridVisible)
    {
        gridVisible.set(pGridVisible);
    }

    /**
     * Gets the grid-visible property.
     *
     * @return a {@link BooleanProperty} tracking whether the grid is visible or
     *         not
     */
    public BooleanProperty gridVisibleProperty()
    {
        return gridVisible;
    }

    /**
     * Checks if snap-to-grid is on.
     *
     * @return the configured snap-to-grid preference, independent of grid spacing
     */
    public boolean isSnapToGridOn()
    {
        return snapToGrid.get();
    }

    boolean canSnapToGrid()
    {
        final double spacing = getGridSpacing();
        return isSnapToGridOn() && Double.isFinite(spacing) && spacing > 0.0;
    }

    /**
     * Sets whether snap-to-grid should be on.
     *
     * @param pSnapToGrid
     *            {@code true} if snap-to-grid should be on, {@code false} if
     *            not
     */
    public void setSnapToGrid(final boolean pSnapToGrid)
    {
        snapToGrid.set(pSnapToGrid);
    }

    /**
     * Gets the snap-to-grid property.
     *
     * @return a {@link BooleanProperty} tracking whether snap-to-grid is on or
     *         off
     */
    public BooleanProperty snapToGridProperty()
    {
        return snapToGrid;
    }

    /**
     * Gets the current grid spacing in pixels.
     *
     * @return the current grid spacing
     */
    public double getGridSpacing()
    {
        return gridSpacing.get();
    }

    /**
     * Sets the grid spacing to be used if the grid is visible and/or
     * snap-to-grid is enabled.
     *
     * <p>
     * Integer values are recommended to avoid sub-pixel positioning effects.
     * </p>
     *
     * @param pGridSpacing
     *         the grid spacing to be used
     */
    public void setGridSpacing(final double pGridSpacing)
    {
        gridSpacing.set(pGridSpacing);
    }

    /**
     * Gets the grid spacing property.
     *
     * @return the grid spacing {@link DoubleProperty}.
     */
    public DoubleProperty gridSpacingProperty()
    {
        return gridSpacing;
    }

    /**
     * Gets the read only property
     *
     * @param pType
     *         {@link EditorElement}
     * @return read only {@link BooleanProperty}
     */
    public BooleanProperty readOnlyProperty(final EditorElement pType)
    {
        Objects.requireNonNull(pType, "ElementType may not be null!");
        return readOnly.computeIfAbsent(pType, k -> new SimpleBooleanProperty());
    }

    /**
     * Returns whether or not the graph is in read only state.
     *
     * @param pType
     *         {@link EditorElement}
     * @return whether or not the graph is in read only state.
     */
    public boolean isReadOnly(final EditorElement pType)
    {
        return pType != null && readOnly.computeIfAbsent(pType, k -> new SimpleBooleanProperty()).get();
    }

    /**
     * @param pType
     *         {@link EditorElement}
     * @param pReadOnly
     *         {@code true} to set the graph editor in read only state or {@code false} (default) for edit state.
     */
    public void setReadOnly(final EditorElement pType, final boolean pReadOnly)
    {
        if (pType != null)
        {
            readOnly.computeIfAbsent(pType, _ -> new SimpleBooleanProperty()).set(pReadOnly);
        }
    }

    /**
     * Additional properties that may be added and referred to in custom skin
     * implementations.
     *
     * @return a map of custom properties
     */
    public ObservableMap<String, String> getCustomProperties()
    {
        return customProperties;
    }

    /**
     * Replaces the strings used by the graph editor, for example the descriptions
     * read out by screen readers.
     *
     * <p>
     * A custom bundle does not have to be complete: every key it does not contain
     * falls back to the English defaults shipped with the library, so adding a new
     * string in a future release cannot break an application with an incomplete
     * translation.
     * </p>
     *
     * @param pResources
     *         the {@link ResourceBundle} to use, or {@code null} to use the bundle
     *         shipped with the library
     */
    public void setResourceBundle(final ResourceBundle pResources)
    {
        resources = pResources;
    }

    /**
     * @return the {@link ResourceBundle} set via {@link #setResourceBundle(ResourceBundle)},
     *         or {@code null} if the library defaults are used
     */
    public ResourceBundle getResourceBundle()
    {
        return resources;
    }

    /**
     * Looks up and formats a localized message.
     *
     * @param pKey
     *         the message key
     * @param pArguments
     *         the {@link MessageFormat} arguments
     * @return the formatted message, or the key itself if it cannot be resolved
     */
    public String getString(final String pKey, final Object... pArguments)
    {
        final String pattern = lookup(Objects.requireNonNull(pKey));
        if (pattern == null)
        {
            // a missing translation must never break the UI
            return pKey;
        }
        return pArguments == null || pArguments.length == 0 ? pattern : MessageFormat.format(pattern, pArguments);
    }

    private String lookup(final String pKey)
    {
        final ResourceBundle custom = resources;
        if (custom != null)
        {
            try
            {
                return custom.getString(pKey);
            }
            catch (final MissingResourceException e)
            {
                // fall through to the shipped defaults
            }
        }
        if (DEFAULT_RESOURCES != null)
        {
            try
            {
                return DEFAULT_RESOURCES.getString(pKey);
            }
            catch (final MissingResourceException e)
            {
                return null;
            }
        }
        return null;
    }

    private static ResourceBundle loadDefaultResources()
    {
        try
        {
            return ResourceBundle.getBundle(DEFAULT_BUNDLE);
        }
        catch (final MissingResourceException e)
        {
            // a repackaged / shaded jar may have dropped the resource - degrade to
            // returning the keys instead of failing class initialization
            return null;
        }
    }

    @Override
    public boolean activateGesture(GraphInputGesture pGesture, Event pEvent, Object pOwner)
    {
        return eventManager.activateGesture(pGesture, pEvent, pOwner);
    }

    @Override
    public boolean finishGesture(GraphInputGesture pExpected, Object pOwner)
    {
        return eventManager.finishGesture(pExpected, pOwner);
    }
}
