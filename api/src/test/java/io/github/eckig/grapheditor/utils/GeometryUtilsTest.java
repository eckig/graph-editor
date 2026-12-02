/*
 * Copyright (C) 2005 - 2014 by TESIS DYNAware GmbH
 */
package io.github.eckig.grapheditor.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Before;
import org.junit.Test;

import io.github.eckig.grapheditor.GConnectionSkin;
import io.github.eckig.grapheditor.GConnectorSkin;
import io.github.eckig.grapheditor.GConnectorStyle;
import io.github.eckig.grapheditor.GJointSkin;
import io.github.eckig.grapheditor.GNodeSkin;
import io.github.eckig.grapheditor.GTailSkin;
import io.github.eckig.grapheditor.SkinLookup;
import io.github.eckig.grapheditor.model.GConnection;
import io.github.eckig.grapheditor.model.GConnector;
import io.github.eckig.grapheditor.model.GJoint;
import io.github.eckig.grapheditor.model.GModel;
import io.github.eckig.grapheditor.model.GNode;
import io.github.eckig.grapheditor.model.GraphFactory;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Point2D;
import javafx.scene.Node;

public class GeometryUtilsTest {

    private static final double NODE_X = 55;
    private static final double NODE_Y = 32;
    private static final double CONNECTOR_CENTER_X = 13;
    private static final double CONNECTOR_CENTER_Y = 29;
    private static final double CONNECTOR_WIDTH = 18;
    private static final double CONNECTOR_HEIGHT = 12;

    private final GModel model = GraphFactory.eINSTANCE.createGModel();
    private final GNode node = GraphFactory.eINSTANCE.createGNode();
    private final GConnector connector = GraphFactory.eINSTANCE.createGConnector();

    private SkinLookup skinLookup;

    @Before
    public void setUp() {

        // Assign some arbitrary position to the node.
        node.setX(NODE_X);
        node.setY(NODE_Y);

        model.getNodes().add(node);
        node.getConnectors().add(connector);

        skinLookup = new MockSkinLoop();
    }

    @Test
    public void jointPositionFallsBackToModelWithoutSkin() {
        final GJoint joint = GraphFactory.eINSTANCE.createGJoint();
        joint.setX(17);
        joint.setY(42);

        assertEquals(new Point2D(17, 42), GeometryUtils.getJointPosition(joint, skinLookup));
    }

    @Test
    public void testGetConnectorPosition() {
        // Should return the absolute position of the center of the connector.
        final Point2D target = new Point2D(NODE_X + CONNECTOR_CENTER_X, NODE_Y + CONNECTOR_CENTER_Y);
        assertEquals(GeometryUtils.getConnectorPosition(connector, skinLookup), target);
    }

    @Test
    public void invalidGridSpacingOnlyDisablesEffectiveSnapping()
    {
        final GraphEditorProperties properties = new GraphEditorProperties();
        properties.setSnapToGrid(true);

        for (final double spacing : new double[] { 0.0, -1.0, Double.NaN,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY })
        {
            properties.gridSpacingProperty().set(spacing);
            assertEquals(properties.snapToGridProperty().get(), properties.isSnapToGridOn());
            assertFalse("spacing " + spacing + " enabled snapping", properties.canSnapToGrid());
            assertTrue("spacing must not overwrite the snap preference", properties.snapToGridProperty().get());
            assertEquals(13.4, GeometryUtils.roundToGridSpacing(properties, 13.4), 0.0);
        }
    }

    @Test
    public void boundGridSpacingDoesNotMutateBoundSnapPreference()
    {
        final GraphEditorProperties properties = new GraphEditorProperties();
        final SimpleDoubleProperty spacing = new SimpleDoubleProperty(1.0);
        final SimpleBooleanProperty snap = new SimpleBooleanProperty(true);
        properties.gridSpacingProperty().bind(spacing);
        properties.snapToGridProperty().bind(snap);

        spacing.set(Double.NaN);
        assertTrue(properties.isSnapToGridOn());
        assertFalse(properties.canSnapToGrid());
        assertTrue(properties.snapToGridProperty().get());
        assertEquals(13.4, GeometryUtils.roundToGridSpacing(properties, 13.4), 0.0);

        spacing.set(2);
        assertTrue("valid spacing must restore effective snapping", properties.canSnapToGrid());
        assertEquals(14, GeometryUtils.roundToGridSpacing(properties, 13.4), 0.0);
    }

    @Test
    public void copyPreservesRawSnapPreferenceWhileSpacingIsInvalid()
    {
        final GraphEditorProperties properties = new GraphEditorProperties();
        properties.setSnapToGrid(true);
        properties.setGridSpacing(0.0);

        final GraphEditorProperties copy = new GraphEditorProperties(properties);
        assertTrue(copy.snapToGridProperty().get());
        assertTrue(copy.isSnapToGridOn());
        assertFalse(copy.canSnapToGrid());
        copy.setGridSpacing(1.0);
        assertTrue(copy.canSnapToGrid());
    }

    @Test
    public void denseGridSpacingRemainsPreciseAtNumericLimits()
    {
        final GraphEditorProperties properties = new GraphEditorProperties();
        properties.setSnapToGrid(true);

        properties.setGridSpacing(Double.MIN_VALUE);
        assertEquals(13.4, GeometryUtils.roundToGridSpacing(properties, 13.4), 0.0);
        assertEquals(Double.MAX_VALUE, GeometryUtils.roundToGridSpacing(properties, Double.MAX_VALUE), 0.0);

        properties.setGridSpacing(Double.MIN_NORMAL);
        assertEquals(Double.MAX_VALUE, GeometryUtils.roundToGridSpacing(properties, Double.MAX_VALUE), 0.0);
    }

    private static class MockSkinLoop implements SkinLookup
    {

        @Override
        public GNodeSkin lookupNode(GNode pNode)
        {
            return new GNodeSkin(pNode)
            {

                {
                    getRoot().relocate(NODE_X, NODE_Y);
                }

                @Override
                protected void selectionChanged(boolean pIsSelected)
                {
                    //  Auto-generated method stub

                }

                @Override
                public void setConnectorSkins(List<GConnectorSkin> pConnectorSkins)
                {
                    //  Auto-generated method stub

                }

                @Override
                public void layoutConnectors()
                {
                    //  Auto-generated method stub

                }

                @Override
                public Point2D getConnectorPosition(GConnectorSkin pConnectorSkin)
                {
                    return new Point2D(CONNECTOR_CENTER_X, CONNECTOR_CENTER_Y);
                }
            };
        }

        @Override
        public GConnectorSkin lookupConnector(GConnector pConnector)
        {
            return new GConnectorSkin(pConnector)
            {

                @Override
                protected void selectionChanged(boolean pIsSelected)
                {
                    //  Auto-generated method stub

                }

                @Override
                public Node getRoot()
                {
                    return null;
                }

                @Override
                public double getWidth()
                {
                    return CONNECTOR_WIDTH;
                }

                @Override
                public double getHeight()
                {
                    return CONNECTOR_HEIGHT;
                }

                @Override
                public void applyStyle(GConnectorStyle pStyle)
                {
                    //  Auto-generated method stub
                }
            };
        }

        @Override
        public GConnectionSkin lookupConnection(GConnection pConnection)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public GJointSkin lookupJoint(GJoint pJoint)
        {
            // joint of a connection skin not using joints
            return null;
        }

        @Override
        public GTailSkin lookupTail(GConnector pConnector)
        {
            throw new UnsupportedOperationException();
        }

    }
}
