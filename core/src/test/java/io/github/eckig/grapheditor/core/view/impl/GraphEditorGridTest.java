package io.github.eckig.grapheditor.core.view.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.ClassRule;
import org.junit.Test;

import io.github.eckig.grapheditor.core.DefaultGraphEditor;
import io.github.eckig.grapheditor.core.utils.JavaFXThreadingRule;
import io.github.eckig.grapheditor.core.view.GraphEditorContainer;
import io.github.eckig.grapheditor.core.view.GraphEditorView;
import io.github.eckig.grapheditor.utils.GraphEditorProperties;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.transform.Scale;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

public class GraphEditorGridTest
{

    @ClassRule
    public static JavaFXThreadingRule javaFXThreadingRule = new JavaFXThreadingRule();

    @Test
    public void pixelProfilesKeepGraphUnitWeightAtQuarterAndFullZoom()
    {
        assertPixelProfile(0.25, 1, 20);
        assertPixelProfile(0.25, 2, 20);
        assertPixelProfile(1, 1, 20);
        assertPixelProfile(1, 2, 20);
        assertPixelProfile(1, 1, 21);
    }

    @Test
    public void fiveThousandPixelViewportHasBoundedRasterTilesAtQuarterZoom()
    {
        final var fixture = container(20_000, 12_000, 5_120, 2_880, 20, 0.25);
        try
        {
            final GraphEditorGrid grid = grid(fixture.view());
            assertEquals(5_120, fixture.container().getWidth(), 0);
            assertEquals(2_880, fixture.container().getHeight(), 0);
            final var viewport = fixture.container().getViewportBounds();
            assertTrue("actual 5K viewport", viewport.getWidth() > 5_100 && viewport.getWidth() <= 5_120);
            assertTrue("actual 5K viewport", viewport.getHeight() > 2_860 && viewport.getHeight() <= 2_880);
            assertTrue(grid.getChildrenUnmodifiable().get(0) instanceof Rectangle);
            assertTrue(grid.getChildrenUnmodifiable().get(1) instanceof Rectangle);
            assertTileBounded(grid);

            final Rectangle raster = (Rectangle) grid.getChildrenUnmodifiable().getFirst();
            assertTrue("raster covers the viewport beyond the model", raster.getBoundsInLocal().getMaxX()
                    >= viewport.getWidth() / fixture.container().getZoom());
            final var parameters = new SnapshotParameters();
            parameters.setViewport(new Rectangle2D(viewport.getWidth() - 64, 240, 48, 48));
            assertGridContrast(fixture.root().snapshot(parameters, null));
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    @Test
    public void standaloneViewRendersRasterAfterSpacingChangeWhilePanned()
    {
        final var properties = new GraphEditorProperties();
        properties.setGridVisible(true);
        final var view = new GraphEditorView(properties);
        view.resize(320, 200);
        view.layout();
        final GraphEditorGrid grid = grid(view);
        grid.setStyle("-grid-color: #e00000;");

        properties.setGridSpacing(20);
        final var stage = new Stage();
        final var root = new Pane(view);
        stage.setScene(new Scene(root, 320, 200));
        stage.show();
        layout(root);
        assertRedIntersection(root.snapshot(null, null), 20, 100);

        final Image original = image(grid);
        properties.setGridSpacing(30);
        layout(root);
        final var changed = root.snapshot(null, null);
        assertRedIntersection(changed, 30, 90);
        assertWhite(changed, 20, 80);
        assertNotEquals(original, image(grid));
        stage.hide();
    }

    @Test
    public void realContainerKeepsPhaseAtBothViewportEdgesAtTwoX()
    {
        final var fixture = container(5_000, 2_000, 640, 480, 30, 2);
        try
        {
            fixture.container().scrollToX(1);
            fixture.container().scrollToY(1);
            layout(fixture.root());

            final var bounds = fixture.container().getViewportBounds();
            assertTrue("test must exercise a negative viewport offset", bounds.getMinX() < -1_000);
            final var image = fixture.root().snapshot(null, null);
            for (final Point2D rootPoint : new Point2D[] {visibleGridPoint(fixture, 35, 35),
                    visibleGridPoint(fixture, 570, 420)})
            {
                assertRedIntersection(image, round(rootPoint.getX()), round(rootPoint.getY()));
            }
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    @Test
    public void fractionalZoomUsesBoundedRasterAndColoredPixels()
    {
        final var fixture = container(2_000, 1_000, 320, 240, 1, 0.375);
        try
        {
            layout(fixture.root());
            assertTileBounded(grid(fixture.view()));
            final double spacing = 11;
            final Point2D line = fixture.view().localToScene(spacing, spacing * 4);
            assertRedIntersection(fixture.root().snapshot(null, null), round(line.getX()), round(line.getY()));
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    @Test
    public void normalPanningReusesRasterTileIdentity()
    {
        final var fixture = container(5_000, 2_000, 320, 240, 20, 1);
        try
        {
            final Image image = image(grid(fixture.view()));
            final ImagePattern pattern = pattern(grid(fixture.view()));
            fixture.container().scrollToX(0.8);
            fixture.container().scrollToY(0.7);
            layout(fixture.root());
            assertSame(image, image(grid(fixture.view())));
            assertSame(pattern, pattern(grid(fixture.view())));
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    @Test
    public void spacingChangeWhilePannedUpdatesOriginAnchoredTile()
    {
        final var fixture = container(5_000, 2_000, 320, 240, 20, 1);
        try
        {
            fixture.container().scrollToX(0.8);
            layout(fixture.root());
            final Image before = image(grid(fixture.view()));
            fixture.view().getEditorProperties().setGridSpacing(30);
            layout(fixture.root());
            assertNotEquals(before, image(grid(fixture.view())));
            assertRedIntersection(fixture.root().snapshot(null, null),
                    round(visibleGridPoint(fixture, 40, 40).getX()), round(visibleGridPoint(fixture, 40, 40).getY()));
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    @Test
    public void hugeAndTinySpacingDoNotCreateModelSizedGeometry()
    {
        final var fixture = container(20_000, 12_000, 640, 480, 1, 1);
        try
        {
            final GraphEditorGrid grid = grid(fixture.view());
            fixture.view().getEditorProperties().setGridSpacing(1e300);
            layout(fixture.root());
            final Path sparse = (Path) grid.getChildrenUnmodifiable().get(2);
            assertTrue(sparse.isVisible());
            assertTrue("sparse grid is viewport bounded", sparse.getElements().size() <= 8);

            fixture.view().getEditorProperties().setGridSpacing(Double.MIN_VALUE);
            layout(fixture.root());
            assertFalse(sparse.isVisible());
            assertTileBounded(grid);

            for (final double invalid : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
            {
                fixture.view().getEditorProperties().setGridSpacing(invalid);
                layout(fixture.root());
                assertTrue(sparse.getElements().isEmpty());
                assertFalse(((Rectangle) grid.getChildrenUnmodifiable().get(0)).getFill() != null);
                assertFalse(((Rectangle) grid.getChildrenUnmodifiable().get(1)).getFill() != null);
            }
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    @Test
    public void standaloneGridStaysInsideItsViewAndSurvivesZeroScale()
    {
        final var properties = new GraphEditorProperties();
        properties.setGridVisible(true);
        properties.setGridSpacing(20);
        final var view = new GraphEditorView(properties);
        view.setManaged(false);
        view.resizeRelocate(100, 50, 80, 80);
        final var root = new Pane(view);
        new Scene(root, 320, 200, Color.WHITE);
        grid(view).setStyle("-grid-color: #e00000;");
        layout(root);
        final var image = root.snapshot(null, null);
        assertWhite(image, 20, 20);
        assertRedIntersection(image, 120, 70);

        view.setScaleX(0);
        layout(root);
        grid(view).layout();
        view.setScaleX(1);
        layout(root);
        assertRedIntersection(root.snapshot(null, null), 120, 70);
    }

    @Test
    public void standaloneSparseGridIsBoundedToSceneAndUpdatesForTransforms()
    {
        final var properties = new GraphEditorProperties();
        properties.setGridVisible(true);
        properties.setGridSpacing(257);
        final var view = new GraphEditorView(properties);
        view.setManaged(false);
        view.resize(1_000_000_000, 1_000_000_000);
        final var root = new Pane(view);
        final var stage = new Stage();
        stage.setScene(new Scene(root, 640, 480));
        stage.show();
        layout(root);

        final GraphEditorGrid grid = grid(view);
        final Path path = (Path) grid.getChildrenUnmodifiable().get(2);
        assertTrue(path.isVisible());
        assertTrue("scene clips sparse paths", path.getElements().size() <= 12);
        view.setTranslateX(-300_000);
        view.setTranslateY(-300_000);
        layout(root);
        final var first = (javafx.scene.shape.MoveTo) path.getElements().getFirst();
        assertTrue("transform changes visible world origin: first=" + first.getX() + ',' + first.getY()
                + " local=" + grid.sceneToLocal(Point2D.ZERO),
                first.getX() > 299_000 || first.getY() > 299_000);
        stage.hide();
    }

    @Test
    public void standaloneGiantExtentsWithoutSceneUseConstantSparseGeometry()
    {
        final var properties = new GraphEditorProperties();
        properties.setGridSpacing(257);
        final var view = new GraphEditorView(properties);
        view.resize(1_000_000_000, 1_000_000_000);
        view.layout();
        final Path path = (Path) grid(view).getChildrenUnmodifiable().get(2);
        assertTrue(path.getElements().size() <= 32);
    }

    @Test
    public void standaloneHugeSpacingUsesBoundedVisiblePath()
    {
        final var properties = new GraphEditorProperties();
        properties.setGridSpacing(1e300);
        final var view = new GraphEditorView(properties);
        view.resize(320, 200);
        final GraphEditorGrid grid = grid(view);
        view.layout();
        grid.layout();
        final Path path = (Path) grid.getChildrenUnmodifiable().get(2);
        assertTrue(path.isVisible());
        assertTrue(path.getElements().size() <= 4);
    }

    private static void assertPixelProfile(final double zoom, final double renderScale, final double spacing)
    {
        final var fixture = container(320, 240, 320, 240, spacing, zoom, renderScale);
        try
        {
            final var parameters = new SnapshotParameters();
            parameters.setFill(Color.WHITE);
            parameters.setTransform(new Scale(renderScale, renderScale));
            final WritableImage image = fixture.root().snapshot(parameters, null);
            final int edge = round(spacing * zoom * renderScale);
            final int orthogonal = round(spacing / 2 * zoom * renderScale);
            assertLineProfile(image, edge, orthogonal, true, zoom, renderScale);
            assertLineProfile(image, orthogonal, edge, false, zoom, renderScale);
        }
        finally
        {
            fixture.stage().hide();
        }
    }

    private static void assertLineProfile(final WritableImage image, final int xEdge, final int yEdge,
            final boolean vertical, final double zoom, final double renderScale)
    {
        final int edge = vertical ? xEdge : yEdge;
        final String context = "zoom=" + zoom + ", renderScale=" + renderScale
                + (vertical ? ", vertical" : ", horizontal");
        double darkestGreen = 1;
        for (int offset = -2; offset <= 1; offset++)
        {
            final Color color = image.getPixelReader().getColor(vertical ? edge + offset : xEdge,
                    vertical ? yEdge : edge + offset);
            darkestGreen = Math.min(darkestGreen, color.getGreen());
        }
        if (zoom < 1)
        {
            assertTrue(context + " low zoom must retain lower contrast, green=" + darkestGreen,
                    darkestGreen >= 0.70 && darkestGreen <= 0.95);
        }
        else
        {
            final double maximumGreen = renderScale > 1 ? 0.30 : 0.15;
            assertTrue(context + " normal zoom must be no lighter than the renderer-adjusted old profile, green="
                    + darkestGreen, darkestGreen <= maximumGreen);
        }
        final int background = edge + 4 * Math.max(1, (int) Math.ceil(renderScale));
        assertEquals(context + " background beyond the stroke", 1,
                image.getPixelReader().getColor(vertical ? background : xEdge,
                        vertical ? yEdge : background).getGreen(), 0.04);
    }

    private static Fixture container(final double modelWidth, final double modelHeight, final double viewportWidth,
            final double viewportHeight, final double spacing, final double zoom)
    {
        return container(modelWidth, modelHeight, viewportWidth, viewportHeight, spacing, zoom, 1);
    }

    private static Fixture container(final double modelWidth, final double modelHeight, final double viewportWidth,
            final double viewportHeight, final double spacing, final double zoom, final double renderScale)
    {
        final var editor = new DefaultGraphEditor();
        editor.getProperties().setGridVisible(true);
        editor.getProperties().setGridSpacing(spacing);
        final GraphEditorView view = (GraphEditorView) editor.getView();
        view.resize(modelWidth, modelHeight);
        view.setMinSize(modelWidth, modelHeight);
        view.setPrefSize(modelWidth, modelHeight);

        final var container = new GraphEditorContainer();
        container.setGraphEditor(editor);
        container.setMinSize(viewportWidth, viewportHeight);
        container.setPrefSize(viewportWidth, viewportHeight);
        container.setMaxSize(viewportWidth, viewportHeight);
        container.resize(viewportWidth, viewportHeight);
        container.setZoom(zoom);
        grid(view).setStyle("-grid-color: #e00000;");

        final var root = new Pane(container);
        final var stage = new Stage();
        stage.setRenderScaleX(renderScale);
        stage.setRenderScaleY(renderScale);
        stage.setScene(new Scene(root, viewportWidth, viewportHeight, Color.WHITE));
        stage.show();
        layout(root);
        return new Fixture(stage, root, container, view);
    }

    private static void layout(final Pane root)
    {
        root.applyCss();
        root.layout();
    }

    private static Point2D visibleGridPoint(final Fixture fixture, final double screenX, final double screenY)
    {
        final Point2D local = fixture.view().sceneToLocal(fixture.root().localToScene(screenX, screenY));
        final double spacing = fixture.view().getEditorProperties().getGridSpacing();
        final double lineX = Math.round(local.getX() / spacing) * spacing;
        final double lineY = Math.round(local.getY() / spacing) * spacing;
        return fixture.view().localToScene(lineX, lineY).subtract(
                fixture.root().localToScene(Point2D.ZERO));
    }

    private static void assertTileBounded(final GraphEditorGrid grid)
    {
        final Rectangle vertical = (Rectangle) grid.getChildrenUnmodifiable().get(0);
        final Rectangle horizontal = (Rectangle) grid.getChildrenUnmodifiable().get(1);
        assertTrue(vertical.isVisible());
        for (final Rectangle rectangle : new Rectangle[] {vertical, horizontal})
        {
            final Image image = ((ImagePattern) rectangle.getFill()).getImage();
            assertNotNull(image);
            assertTrue(image.getWidth() <= 256);
            assertTrue(image.getHeight() <= 256);
        }
    }

    private static Image image(final GraphEditorGrid grid)
    {
        return pattern(grid).getImage();
    }

    private static ImagePattern pattern(final GraphEditorGrid grid)
    {
        return (ImagePattern) ((Rectangle) grid.getChildrenUnmodifiable().get(0)).getFill();
    }

    private static GraphEditorGrid grid(final GraphEditorView view)
    {
        return (GraphEditorGrid) view.getChildrenUnmodifiable().getFirst();
    }

    private static void assertGridContrast(final WritableImage image)
    {
        boolean red = false;
        boolean clear = false;
        for (int y = 0; y < image.getHeight() && (!red || !clear); y++)
        {
            for (int x = 0; x < image.getWidth() && (!red || !clear); x++)
            {
                final Color color = image.getPixelReader().getColor(x, y);
                red |= color.getRed() > 0.7 && color.getGreen() < 0.98;
                clear |= color.getRed() > 0.95 && color.getGreen() > 0.95 && color.getBlue() > 0.95;
            }
        }
        assertTrue("crop contains a grid line and clear space", red && clear);
    }

    private static void assertRedIntersection(final WritableImage image, final int x, final int y)
    {
        assertColoredNear(image, x, y, true);
        assertColoredNear(image, x, y, false);
    }

    private static void assertColoredNear(final WritableImage image, final int x, final int y, final boolean horizontal)
    {
        double green = 1;
        Color sample = null;
        for (int offset = -2; offset <= 2; offset++)
        {
            final int sampleX = x + (horizontal ? offset : 0);
            final int sampleY = y + (horizontal ? 0 : offset);
            if (sampleX >= 0 && sampleY >= 0 && sampleX < image.getWidth() && sampleY < image.getHeight())
            {
                final Color color = image.getPixelReader().getColor(sampleX, sampleY);
                if (color.getGreen() < green)
                {
                    green = color.getGreen();
                    sample = color;
                }
            }
        }
        assertTrue("expected " + (horizontal ? "vertical" : "horizontal") + " grid color within 2px of "
                + x + ',' + y + " but darkest was " + sample, sample != null && sample.getRed() > 0.7
                && sample.getGreen() < 0.98);
    }

    private static void assertWhite(final WritableImage image, final int x, final int y)
    {
        final Color color = image.getPixelReader().getColor(x, y);
        assertTrue("expected background at " + x + ',' + y + " but was " + color,
                color.getRed() > 0.95 && color.getGreen() > 0.95 && color.getBlue() > 0.95);
    }

    private static int round(final double value)
    {
        return (int) Math.round(value);
    }

    private record Fixture(Stage stage, Pane root, GraphEditorContainer container, GraphEditorView view)
    {
    }
}
