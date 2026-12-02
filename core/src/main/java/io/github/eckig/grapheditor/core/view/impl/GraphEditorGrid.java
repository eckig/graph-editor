package io.github.eckig.grapheditor.core.view.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.eckig.grapheditor.core.DefaultGraphEditor;
import io.github.eckig.grapheditor.utils.GraphEditorProperties;
import javafx.beans.InvalidationListener;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.DoublePropertyBase;
import javafx.css.CssMetaData;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.stage.Window;


/**
 * <p>The alignment grid that appears in the background of the editor.</p>
 *
 * <p>The grid should not interfere with the layout of its parent or mouse events.</p>
 */
public class GraphEditorGrid extends Region
{

    private static final double GRID_LINE_SCREEN_WIDTH = 1;
    private static final double MIN_SCREEN_SPACING = 4;
    private static final int MAX_TILE_SIZE = 256;
    private static final int MAX_SCENELESS_LINES = 8;
    private static final String STYLE_CLASS = "graph-editor-grid";
    private static final String GRID_COLOR_SELECTOR = "-grid-color";
    private static final String GRID_COLOR_PROPERTY_NAME = "gridColor";

    private static final Color DEFAULT_GRID_COLOR = Color.rgb(222, 248, 255);

    private boolean mNeedsLayout = true;
    private double mZoom = 1;
    private double mPaintedWidth = -1;
    private double mPaintedHeight = -1;
    private double mTileSpacing = -1;
    private double mTileZoom = -1;
    private double mRenderScaleX = 1;
    private double mRenderScaleY = 1;
    private double mTileRenderScaleX = -1;
    private double mTileRenderScaleY = -1;
    private Color mTileColor;
    private Window mWindow;
    private WritableImage mVerticalImage;
    private ImagePattern mVerticalPattern;
    private ImagePattern mHorizontalPattern;
    private Bounds mViewport = BoundsHelper.EMPTY;
    private final InvalidationListener mSceneSizeListener = _ -> invalidatePaint();
    private final InvalidationListener mSceneWindowListener = _ -> updateWindow();
    private final InvalidationListener mWindowListener = _ -> updateRenderScale();
    private final Rectangle mVerticalLines = new Rectangle();
    private final Rectangle mHorizontalLines = new Rectangle();
    private final Path mSparseGrid = new Path();

    private final StyleableObjectProperty<Color> mGridColor = new StyleableObjectProperty<>(DEFAULT_GRID_COLOR)
    {

        @Override
        public CssMetaData<? extends Styleable, Color> getCssMetaData()
        {
            return StyleableProperties.GRID_COLOR;
        }

        @Override
        public Object getBean()
        {
            return GraphEditorGrid.this;
        }

        @Override
        public String getName()
        {
            return GRID_COLOR_PROPERTY_NAME;
        }

        @Override
        protected void invalidated()
        {
            mNeedsLayout = true;
            requestLayout();
        }
    };

    private final DoubleProperty mGridSpacing = new DoublePropertyBase(GraphEditorProperties.DEFAULT_GRID_SPACING)
    {

        @Override
        public Object getBean()
        {
            return GraphEditorGrid.this;
        }

        @Override
        public String getName()
        {
            return "gridSpacing";
        }

        @Override
        protected void invalidated()
        {
            mNeedsLayout = true;
            requestLayout();
        }

    };

    /**
     * Creates a new grid manager. Only one instance should exist per {@link DefaultGraphEditor} instance.
     */
    public GraphEditorGrid()
    {
        setManaged(false);
        setMouseTransparent(true);
        getStyleClass().add(STYLE_CLASS);
        for (final Rectangle rectangle : new Rectangle[] {mVerticalLines, mHorizontalLines})
        {
            rectangle.setCache(false);
            rectangle.setManaged(false);
            rectangle.setSmooth(false);
        }
        mSparseGrid.setFill(null);
        mSparseGrid.setStrokeLineCap(StrokeLineCap.BUTT);
        mSparseGrid.setManaged(false);
        getChildren().addAll(mVerticalLines, mHorizontalLines, mSparseGrid);
        sceneProperty().addListener((_, oldScene, newScene) ->
        {
            if (oldScene != null)
            {
                oldScene.widthProperty().removeListener(mSceneSizeListener);
                oldScene.heightProperty().removeListener(mSceneSizeListener);
                oldScene.windowProperty().removeListener(mSceneWindowListener);
            }
            if (newScene != null)
            {
                newScene.widthProperty().addListener(mSceneSizeListener);
                newScene.heightProperty().addListener(mSceneSizeListener);
                newScene.windowProperty().addListener(mSceneWindowListener);
            }
            updateWindow();
        });
        localToSceneTransformProperty().addListener(_ -> invalidatePaint());
    }

    @Override
    protected void layoutChildren()
    {
        final double width = getWidth();
        final double height = getHeight();
        if (!mNeedsLayout && Double.compare(width, mPaintedWidth) == 0
                && Double.compare(height, mPaintedHeight) == 0)
        {
            return;
        }

        final double spacing = visibleSpacing(getGridSpacing());
        final double screenSpacing = spacing * mZoom;
        final Bounds visible = visibleBounds(width, height);
        final double physicalWidth = screenSpacing * mRenderScaleX;
        final double physicalHeight = screenSpacing * mRenderScaleY;
        final boolean rasterMode = isValid(spacing) && isValid(mZoom) && isValid(physicalWidth)
                && isValid(physicalHeight) && physicalWidth <= MAX_TILE_SIZE && physicalHeight <= MAX_TILE_SIZE;
        mVerticalLines.setVisible(rasterMode);
        mHorizontalLines.setVisible(rasterMode);
        mSparseGrid.setVisible(!rasterMode);

        if (visible != null && visible.getWidth() > 0 && visible.getHeight() > 0 && isValid(mZoom) && isValid(spacing))
        {
            if (rasterMode)
            {
                // At low zoom the viewport can extend past the model. Keep the pattern anchored at (0, 0).
                resizeRasterGrid(Math.max(width, visible.getMaxX()), Math.max(height, visible.getMaxY()));
                paintRasterGrid(spacing);
            }
            else
            {
                paintSparseGrid(visible, spacing);
            }
        }
        else
        {
            clearGrid();
        }
        mPaintedWidth = width;
        mPaintedHeight = height;
        mNeedsLayout = false;
    }

    private static boolean isValid(final double value)
    {
        return Double.isFinite(value) && value > 0;
    }

    private double visibleSpacing(final double spacing)
    {
        if (!isValid(spacing) || !isValid(mZoom))
        {
            return spacing;
        }

        final double screenSpacing = spacing * mZoom;
        if (screenSpacing >= MIN_SCREEN_SPACING)
        {
            return spacing;
        }

        final double ratio = MIN_SCREEN_SPACING / screenSpacing;
        if (Double.isFinite(ratio))
        {
            return spacing * Math.ceil(ratio);
        }

        // Product overflow occurs for subnormal spacings before an integer ratio can be represented.
        // Scale by powers of two until reaching a legible distance without ever saturating an integer loop.
        final double target = MIN_SCREEN_SPACING / mZoom;
        int exponent = Math.getExponent(target) - Math.getExponent(spacing);
        double scaled = Math.scalb(spacing, exponent);
        while (scaled < target)
        {
            scaled = Math.scalb(scaled, 1);
        }
        return scaled;
    }

    private Bounds visibleBounds(final double width, final double height)
    {
        if (mViewport != BoundsHelper.EMPTY)
        {
            final double visibleWidth = mViewport.getWidth() / mZoom;
            final double visibleHeight = mViewport.getHeight() / mZoom;
            return new BoundingBox(-mViewport.getMinX() / mZoom, -mViewport.getMinY() / mZoom,
                    visibleWidth, visibleHeight);
        }
        if (getScene() == null)
        {
            return new BoundingBox(0, 0, width, height);
        }
        final var scene = getScene();
        final Bounds mapped = sceneToLocal(new BoundingBox(0, 0, scene.getWidth(), scene.getHeight()));
        if (mapped == null)
        {
            return null; // A zero-scale transform cannot be inverted.
        }
        final double x = Math.max(0, mapped.getMinX());
        final double y = Math.max(0, mapped.getMinY());
        return new BoundingBox(x, y, Math.max(0, Math.min(width, mapped.getMaxX()) - x),
                Math.max(0, Math.min(height, mapped.getMaxY()) - y));
    }

    private void resizeRasterGrid(final double width, final double height)
    {
        for (final Rectangle rectangle : new Rectangle[] {mVerticalLines, mHorizontalLines})
        {
            rectangle.relocate(0, 0);
            rectangle.setWidth(width);
            rectangle.setHeight(height);
        }
    }

    private void paintRasterGrid(final double spacing)
    {
        final double physicalPeriodX = spacing * mZoom * mRenderScaleX;
        final double physicalPeriodY = spacing * mZoom * mRenderScaleY;
        final Color color = mGridColor.get();
        if (mVerticalImage == null || Double.compare(mTileSpacing, spacing) != 0
                || Double.compare(mTileZoom, mZoom) != 0 || Double.compare(mTileRenderScaleX, mRenderScaleX) != 0
                || Double.compare(mTileRenderScaleY, mRenderScaleY) != 0 || !color.equals(mTileColor))
        {
            mVerticalImage = createStrip(physicalPeriodX, mZoom * mRenderScaleX, color, true);
            final WritableImage horizontalImage = createStrip(physicalPeriodY, mZoom * mRenderScaleY, color, false);
            mVerticalPattern = new ImagePattern(mVerticalImage, stripeOrigin(spacing, mVerticalImage.getWidth()),
                    0, spacing, 1, false);
            mHorizontalPattern = new ImagePattern(horizontalImage, 0, stripeOrigin(spacing, horizontalImage.getHeight()),
                    1, spacing, false);
            mTileSpacing = spacing;
            mTileZoom = mZoom;
            mTileRenderScaleX = mRenderScaleX;
            mTileRenderScaleY = mRenderScaleY;
            mTileColor = color;
        }
        mVerticalLines.setFill(mVerticalPattern);
        mHorizontalLines.setFill(mHorizontalPattern);
    }

    private static double stripeOrigin(final double spacing, final double samples)
    {
        // Anchor the stroke's trailing edge on the graph lattice, including for odd-sized strips.
        return -Math.floor(samples / 2) * spacing / samples;
    }

    private static WritableImage createStrip(final double physicalPeriod, final double physicalWeight,
            final Color color, final boolean vertical)
    {
        final int samples = Math.max(1, Math.min(MAX_TILE_SIZE, (int) Math.ceil(physicalPeriod)));
        final WritableImage image = vertical ? new WritableImage(samples, 1) : new WritableImage(1, samples);
        final var writer = image.getPixelWriter();
        final double lineEnd = Math.floor(samples / 2.0);
        final double lineStart = lineEnd - physicalWeight;
        for (int sample = 0; sample < samples; sample++)
        {
            final double coverage = Math.max(0, Math.min(lineEnd, sample + 1) - Math.max(lineStart, sample));
            final Color sampled = coverage == 0
                    ? Color.TRANSPARENT
                    : new Color(color.getRed(), color.getGreen(), color.getBlue(),
                            color.getOpacity() * Math.min(1, coverage));
            writer.setColor(vertical ? sample : 0, vertical ? 0 : sample, sampled);
        }
        return image;
    }

    private void paintSparseGrid(final Bounds visible, final double spacing)
    {
        mVerticalLines.setFill(null);
        mHorizontalLines.setFill(null);
        final var elements = mSparseGrid.getElements();
        elements.clear();
        mSparseGrid.setStroke(mGridColor.get());
        mSparseGrid.setStrokeWidth(GRID_LINE_SCREEN_WIDTH);

        final double minX = visible.getMinX();
        final double minY = visible.getMinY();
        final double maxX = visible.getMaxX();
        final double maxY = visible.getMaxY();
        addVerticalLines(elements, minX, maxX, minY, maxY, spacing);
        addHorizontalLines(elements, minX, maxX, minY, maxY, spacing);
    }

    private void addVerticalLines(final List<javafx.scene.shape.PathElement> elements, final double minX,
            final double maxX, final double minY, final double maxY, final double spacing)
    {
        final double first = Math.ceil(minX / spacing) * spacing;
        final int limit = getScene() == null ? MAX_SCENELESS_LINES : Integer.MAX_VALUE;
        int count = 0;
        for (double x = first; x <= maxX && count < limit; x += spacing)
        {
            elements.add(new MoveTo(x - 0.5, minY));
            elements.add(new LineTo(x - 0.5, maxY));
            count++;
        }
    }

    private void addHorizontalLines(final List<javafx.scene.shape.PathElement> elements, final double minX,
            final double maxX, final double minY, final double maxY, final double spacing)
    {
        final double first = Math.ceil(minY / spacing) * spacing;
        final int limit = getScene() == null ? MAX_SCENELESS_LINES : Integer.MAX_VALUE;
        int count = 0;
        for (double y = first; y <= maxY && count < limit; y += spacing)
        {
            elements.add(new MoveTo(minX, y - 0.5));
            elements.add(new LineTo(maxX, y - 0.5));
            count++;
        }
    }

    private void clearGrid()
    {
        mVerticalLines.setFill(null);
        mHorizontalLines.setFill(null);
        mSparseGrid.getElements().clear();
    }

    private void updateWindow()
    {
        final Window window = getScene() == null ? null : getScene().getWindow();
        if (mWindow != window)
        {
            if (mWindow != null)
            {
                mWindow.renderScaleXProperty().removeListener(mWindowListener);
                mWindow.renderScaleYProperty().removeListener(mWindowListener);
            }
            mWindow = window;
            if (mWindow != null)
            {
                mWindow.renderScaleXProperty().addListener(mWindowListener);
                mWindow.renderScaleYProperty().addListener(mWindowListener);
            }
        }
        updateRenderScale();
    }

    private void updateRenderScale()
    {
        mRenderScaleX = validScale(mWindow == null ? 1 : mWindow.getRenderScaleX());
        mRenderScaleY = validScale(mWindow == null ? 1 : mWindow.getRenderScaleY());
        invalidatePaint();
    }

    private static double validScale(final double scale)
    {
        return Double.isFinite(scale) && scale > 0 ? scale : 1;
    }

    private void invalidatePaint()
    {
        mNeedsLayout = true;
        requestLayout();
    }

    /**
     * Updates the zoom used to keep dense grids legible and raster strokes approximately one screen pixel wide.
     *
     * @param pZoom
     *         current content zoom
     */
    public void setZoom(final double pZoom)
    {
        if (Double.compare(mZoom, pZoom) != 0)
        {
            mZoom = pZoom;
            mNeedsLayout = true;
            requestLayout();
        }
    }

    /**
     * Updates the viewport in graph-content coordinates so sparse grids contain only visible lines.
     *
     * @param pViewport
     *         panning-window viewport bounds
     */
    public void setViewport(final Bounds pViewport)
    {
        final Bounds viewport = pViewport == null ? BoundsHelper.EMPTY : pViewport;
        if (!mViewport.equals(viewport))
        {
            mViewport = viewport;
        }
        // The viewport object is unchanged when an ancestor transform moves the same visible scene area over the graph.
        invalidatePaint();
    }

    /**
     * Gets the current grid spacing in pixels.
     *
     * @return the current grid spacing
     */
    public double getGridSpacing()
    {
        return mGridSpacing.get();
    }

    /**
     * Sets the grid spacing to be used if the grid is visible and/or snap-to-grid is enabled.
     *
     * @param gridSpacing
     *         grid spacing to use
     */
    public void setGridSpacing(final double gridSpacing)
    {
        mGridSpacing.set(gridSpacing);
    }

    /**
     * Gets the grid spacing property.
     *
     * @return the grid spacing property
     */
    public DoubleProperty gridSpacingProperty()
    {
        return mGridSpacing;
    }

    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData()
    {
        return StyleableProperties.STYLEABLES;
    }

    private static final class BoundsHelper
    {
        private static final Bounds EMPTY = new BoundingBox(0, 0, 0, 0);

        private BoundsHelper()
        {
        }
    }

    /** CSS metadata for the grid. */
    private static class StyleableProperties
    {
        private static final CssMetaData<GraphEditorGrid, Color> GRID_COLOR = new CssMetaData<>(GRID_COLOR_SELECTOR,
                StyleConverter.getColorConverter())
        {
            @Override
            public boolean isSettable(final GraphEditorGrid node)
            {
                return !node.mGridColor.isBound();
            }

            @Override
            public StyleableProperty<Color> getStyleableProperty(final GraphEditorGrid node)
            {
                return node.mGridColor;
            }
        };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static
        {
            final List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Node.getClassCssMetaData());
            styleables.add(GRID_COLOR);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }
}
