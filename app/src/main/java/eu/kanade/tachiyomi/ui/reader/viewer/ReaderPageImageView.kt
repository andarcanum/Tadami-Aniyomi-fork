package eu.kanade.tachiyomi.ui.reader.viewer

import android.content.Context
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.AttrRes
import androidx.annotation.CallSuper
import androidx.annotation.StyleRes
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.os.postDelayed
import androidx.core.view.isVisible
import coil3.asDrawable
import coil3.dispose
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.davemorrissey.labs.subscaleview.ImageSource
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView.EASE_IN_OUT_QUAD
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView.EASE_OUT_QUAD
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView.SCALE_TYPE_CENTER_INSIDE
import com.davemorrissey.labs.subscaleview.decoder.ImageRegionDecoder
import com.davemorrissey.labs.subscaleview.provider.StreamInputProvider
import com.github.chrisbanes.photoview.PhotoView
import eu.kanade.tachiyomi.data.coil.AnimatedNativeDrawable
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerSubsamplingImageView
import eu.kanade.tachiyomi.ui.reader.viewer.panel.MangaPanelDetector
import eu.kanade.tachiyomi.ui.reader.viewer.panel.PanelRect
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonBorderDetector
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonSubsamplingImageView
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import eu.kanade.tachiyomi.util.view.isVisibleOnScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil
import java.io.Closeable
import java.io.InputStream

/**
 * A wrapper view for showing page image.
 *
 * Animated image will be drawn by [PhotoView] while [SubsamplingScaleImageView] will take non-animated image.
 *
 * @param isWebtoon if true, [WebtoonSubsamplingImageView] will be used instead of [SubsamplingScaleImageView]
 * and [AppCompatImageView] will be used instead of [PhotoView]
 */
open class ReaderPageImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    @AttrRes defStyleAttrs: Int = 0,
    @StyleRes defStyleRes: Int = 0,
    private val isWebtoon: Boolean = false,
) : FrameLayout(context, attrs, defStyleAttrs, defStyleRes) {

    private var pageView: View? = null

    private var config: Config? = null

    private var scope: CoroutineScope? = null
    private var smartFitJob: Job? = null
    private var pendingSmartFit: PendingSmartFit? = null
    private var pendingAnimatedImage: PendingSmartFit? = null
    private var landscapeZoomRunnable: Runnable? = null

    /**
     * In-flight Coil request for the current image. Tracked so a rebind (or recycle) cancels it:
     * an orphaned request's onError/onSuccess used to land on the NEXT page bound into this view,
     * marking a healthy page as failed or overwriting the new image.
     */
    private var coilDisposable: Disposable? = null
    private var isInViewport: Boolean = true

    fun setInViewport(visible: Boolean) {
        if (isInViewport == visible) return
        isInViewport = visible
        val animatable = (pageView as? ImageView)?.drawable as? Animatable ?: return
        if (visible && isAttachedToWindow) {
            if (!animatable.isRunning) {
                animatable.start()
            }
        } else if (!visible) {
            if (animatable.isRunning) {
                animatable.stop()
            }
        }
    }

    private fun cancelCoilRequest() {
        coilDisposable?.dispose()
        coilDisposable = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        (pageView as? SubsamplingScaleImageView)?.setHardwareTilesEnabled(
            isHardwareAccelerated && (config?.hardwareTilesEnabled ?: true),
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            refreshPageRenderEffect()
        }
        if (isInViewport) {
            val animatable = (pageView as? ImageView)?.drawable as? Animatable
            if (animatable != null && !animatable.isRunning) {
                animatable.start()
            }
        }
        val pending = pendingSmartFit
        if (pending != null && smartFitJob == null) {
            setNonAnimatedImage(pending.data, pending.config)
        }
        val pendingAnim = pendingAnimatedImage
        if (pendingAnim != null && coilDisposable == null) {
            setAnimatedImage(pendingAnim.data, pendingAnim.config)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope?.let {
            if (it.isActive) {
                it.cancel()
            }
        }
        scope = null
        smartFitJob?.cancel()
        smartFitJob = null
        cancelCoilRequest()
        cancelLandscapeZoom()
        val animatable = (pageView as? ImageView)?.drawable as? Animatable
        if (animatable != null && animatable.isRunning) {
            animatable.stop()
        }
    }

    private fun cancelLandscapeZoom() {
        landscapeZoomRunnable?.let { handler?.removeCallbacks(it) }
        landscapeZoomRunnable = null
    }

    private var tileLoadErrorDispatched: Boolean = false

    var lastImageLoadError: Throwable? = null
        private set

    var onImageLoaded: (() -> Unit)? = null
    var onImageLoadError: (() -> Unit)? = null
    var onTileLoadError: ((Exception) -> Unit)? = null
    var onScaleChanged: ((newScale: Float) -> Unit)? = null
    var onCenterChanged: ((newCenter: PointF?) -> Unit)? = null
    var onViewClicked: (() -> Unit)? = null
    var onHdrChanged: ((Boolean) -> Unit)? = null

    private var boundAnalysisKey: String? = null
    private var boundPageColorStats: PageColorStats? = null
    private var isHdrPage: Boolean = false
    internal var onColorAnalysisRequested: (() -> Unit)? = null

    private fun dispatchHdrChanged(hdr: Boolean) {
        if (isHdrPage != hdr) {
            isHdrPage = hdr
            refreshPageRenderEffect()
        }
        onHdrChanged?.invoke(hdr)
    }

    internal fun bindAnalysisKey(key: String?) {
        boundAnalysisKey = key
        boundPageColorStats = key?.let(ReaderPageStatsCache::get)
        refreshPageRenderEffect()
    }

    internal fun setPageColorStats(key: String, stats: PageColorStats?) {
        if (boundAnalysisKey != key) return
        boundPageColorStats = stats
        refreshPageRenderEffect()
    }

    internal fun refreshPageRenderEffect() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val effect = ReaderRenderEffects.resolveEffectFor(
                stats = boundPageColorStats,
                isHdr = isHdrPage,
            ) as? android.graphics.RenderEffect
            applyPageRenderEffect(effect)
        }
    }

    internal fun requestColorAnalysisIfNeeded() {
        onColorAnalysisRequested?.invoke()
    }

    val isHdr: Boolean
        get() = when (val view = pageView) {
            is SubsamplingScaleImageView -> view.isHdr
            is AppCompatImageView -> (view.drawable as? AnimatedNativeDrawable)?.isHdr == true
            else -> false
        }

    /**
     * For automatic background. Will be set as background color when [onImageLoaded] is called.
     */
    var pageBackground: Drawable? = null

    @CallSuper
    open fun onImageLoaded() {
        lastImageLoadError = null
        onImageLoaded?.invoke()
        background = pageBackground
    }

    @CallSuper
    open fun onImageLoadError() {
        onImageLoadError?.invoke()
    }

    private fun dispatchImageLoadError(error: Throwable?) {
        lastImageLoadError = error
        onImageLoadError()
    }

    @CallSuper
    open fun onTileLoadError(e: Exception) {
        if (tileLoadErrorDispatched) return
        tileLoadErrorDispatched = true
        (pageView as? SubsamplingScaleImageView)?.let { view ->
            view.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            if (view.isHardwareTilesEnabled) {
                view.setHardwareTilesEnabled(false)
            }
        }
        onTileLoadError?.invoke(e)
    }

    @CallSuper
    open fun onScaleChanged(newScale: Float) {
        onScaleChanged?.invoke(newScale)
    }

    @CallSuper
    open fun onCenterChanged(newCenter: PointF?) {
        onCenterChanged?.invoke(newCenter)
    }

    @CallSuper
    open fun onViewClicked() {
        onViewClicked?.invoke()
    }

    open fun onPageSelected(forward: Boolean) {
        with(pageView as? SubsamplingScaleImageView) {
            if (this == null) return
            if (isReady) {
                (this as? PagerSubsamplingImageView)?.applySmartScaleIfNeeded()
                landscapeZoom(forward)
            } else {
                setOnImageEventListener(
                    object : SubsamplingScaleImageView.DefaultOnImageEventListener() {
                        override fun onReady() {
                            (this@with as? PagerSubsamplingImageView)?.applySmartScaleIfNeeded()
                            setupZoom(config)
                            landscapeZoom(forward)
                            this@ReaderPageImageView.dispatchHdrChanged(isHdr)
                            this@ReaderPageImageView.onImageLoaded()
                        }

                        override fun onImageLoaded() {
                            this@ReaderPageImageView.dispatchHdrChanged(isHdr)
                        }

                        override fun onImageLoadError(e: Exception) {
                            this@ReaderPageImageView.dispatchImageLoadError(e)
                        }

                        override fun onTileLoadError(e: Exception) {
                            this@ReaderPageImageView.onTileLoadError(e)
                        }
                    },
                )
            }
        }
    }

    private fun SubsamplingScaleImageView.landscapeZoom(forward: Boolean) {
        val isCenterInsideOrSmart = config != null && (
            config!!.minimumScaleType == SCALE_TYPE_CENTER_INSIDE ||
                config!!.minimumScaleType == SubsamplingScaleImageView.SCALE_TYPE_SMART_FIT
            )
        if (config != null &&
            config!!.landscapeZoom &&
            isCenterInsideOrSmart &&
            sWidth > sHeight &&
            scale == minScale
        ) {
            // Track the delayed runnable: a stale callback firing after a fast page flip or a
            // detach used to zoom the wrong/recycled view.
            cancelLandscapeZoom()
            val runnable = Runnable {
                landscapeZoomRunnable = null
                if (!isReady || sHeight <= 0 || height <= 0) return@Runnable
                val currentConfig = config ?: return@Runnable
                val point = when (currentConfig.zoomStartPosition) {
                    ZoomStartPosition.LEFT -> if (forward) {
                        PointF(0F, 0F)
                    } else {
                        PointF(
                            sWidth.toFloat(),
                            0F,
                        )
                    }
                    ZoomStartPosition.RIGHT -> if (forward) {
                        PointF(sWidth.toFloat(), 0F)
                    } else {
                        PointF(
                            0F,
                            0F,
                        )
                    }
                    ZoomStartPosition.CENTER -> center
                }

                val targetScale = height.toFloat() / sHeight.toFloat()
                animateScaleAndCenter(targetScale, point)?.apply {
                    withDuration(500)
                        .withEasing(EASE_IN_OUT_QUAD)
                        .withInterruptible(true)
                        .start()
                }
            }
            landscapeZoomRunnable = runnable
            handler?.postDelayed(runnable, 500)
        }
    }

    fun setImage(drawable: Drawable, config: Config) {
        cancelLandscapeZoom()
        this.config = config
        lastImageLoadError = null
        pendingSmartFit = null
        pendingAnimatedImage = null
        smartFitJob?.cancel()
        smartFitJob = null
        cancelCoilRequest()
        if (drawable is Animatable) {
            prepareAnimatedImageView()
            setAnimatedImage(drawable, config)
        } else {
            prepareNonAnimatedImageView()
            setNonAnimatedImage(drawable, config)
        }
    }

    fun setImage(source: BufferedSource, isAnimated: Boolean, config: Config) {
        setImageInternal(source, isAnimated, config)
    }

    fun setImage(streamFn: () -> InputStream, isAnimated: Boolean, config: Config) {
        setImageInternal(StreamSource(streamFn), isAnimated, config)
    }

    private fun setImageInternal(data: Any, isAnimated: Boolean, config: Config) {
        cancelLandscapeZoom()
        this.config = config
        lastImageLoadError = null
        tileLoadErrorDispatched = false
        pendingSmartFit = null
        pendingAnimatedImage = null
        smartFitJob?.cancel()
        smartFitJob = null
        cancelCoilRequest()
        if (isAnimated) {
            prepareAnimatedImageView()
            setAnimatedImage(data, config)
        } else {
            prepareNonAnimatedImageView()
            setNonAnimatedImage(data, config)
        }
    }

    open fun recycle() {
        isInViewport = true
        lastImageLoadError = null
        tileLoadErrorDispatched = false
        pendingSmartFit = null
        pendingAnimatedImage = null
        smartFitJob?.cancel()
        smartFitJob = null
        cancelLandscapeZoom()
        cancelCoilRequest()
        boundAnalysisKey = null
        boundPageColorStats = null
        isHdrPage = false
        onColorAnalysisRequested = null
        dispatchHdrChanged(false)
        pageView?.let {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                it.setRenderEffect(null)
            }
            when (it) {
                is SubsamplingScaleImageView -> it.recycle()
                is AppCompatImageView -> releaseAnimatedDrawable(it)
            }
            it.isVisible = false
        }
    }

    internal fun applyPageRenderEffect(effect: android.graphics.RenderEffect?) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            // Tall Webtoon strips (often >16,384 px) exceed HWUI MAX_TEXTURE_SIZE, causing
            // per-view RenderEffect to be silently dropped. Webtoon applies its chapter-wide
            // RenderEffect onto the screen-sized viewerContainer instead.
            pageView?.setRenderEffect(if (isWebtoon) null else effect)
        }
    }

    private fun releaseAnimatedDrawable(view: AppCompatImageView) {
        val current = view.drawable
        view.setImageDrawable(null)
        (current as? Animatable)?.stop()
        (current as? Closeable)?.close()
        view.dispose()
    }

    private var decodePriorityBoost: Boolean = true

    fun setDecodePriorityBoost(boost: Boolean) {
        decodePriorityBoost = boost
        (pageView as? SubsamplingScaleImageView)?.setDecodePriorityBoost(boost)
    }

    fun trimMemory(level: Int) {
        (pageView as? SubsamplingScaleImageView)?.trimMemory(level)
    }

    fun retryFailedTiles(): Boolean {
        return (pageView as? SubsamplingScaleImageView)?.retryFailedTiles() == true
    }

    /**
     * Check if the image can be panned to the left
     */
    fun canPanLeft(): Boolean = canPan { it.left }

    /**
     * Check if the image can be panned to the right
     */
    fun canPanRight(): Boolean = canPan { it.right }

    /**
     * Check whether the image can be panned.
     * @param fn a function that returns the direction to check for
     */
    private fun canPan(fn: (RectF) -> Float): Boolean {
        (pageView as? SubsamplingScaleImageView)?.let { view ->
            RectF().let {
                view.getPanRemaining(it)
                return fn(it) > 1
            }
        }
        return false
    }

    /**
     * Pans the image to the left by a screen's width worth.
     */
    fun panLeft() {
        pan { center, view -> center.also { it.x -= view.width / view.scale } }
    }

    /**
     * Pans the image to the right by a screen's width worth.
     */
    fun panRight() {
        pan { center, view -> center.also { it.x += view.width / view.scale } }
    }

    /**
     * Smoothly animates the subsampling image viewport to frame [panel] in guided panel mode.
     * Returns true if the animation was started.
     */
    fun animateToPanel(panel: PanelRect, durationMs: Int = 320): Boolean {
        val view = pageView as? SubsamplingScaleImageView ?: return false
        if (!view.isReady || view.width <= 0 || view.height <= 0) return false
        val target = MangaPanelDetector.computeCameraTarget(
            panel = panel,
            sourceWidth = view.sWidth,
            sourceHeight = view.sHeight,
            viewWidth = view.width,
            viewHeight = view.height,
            minScale = view.minScale,
            maxScale = view.maxScale,
        ) ?: return false
        val anim = view.animateScaleAndCenter(
            target.scale,
            PointF(target.centerX, target.centerY),
        ) ?: return false
        anim.withDuration(durationMs.getSystemScaledDuration().toLong())
            .withEasing(EASE_IN_OUT_QUAD)
            .withInterruptible(true)
            .start()
        return true
    }

    /**
     * Smoothly returns the subsampling image viewport back to full-page overview.
     */
    fun resetToFullPage(durationMs: Int = 260): Boolean {
        val view = pageView as? SubsamplingScaleImageView ?: return false
        if (!view.isReady || view.sWidth <= 0 || view.sHeight <= 0) return false
        val anim = view.animateScaleAndCenter(
            view.minScale,
            PointF(view.sWidth * 0.5f, view.sHeight * 0.5f),
        ) ?: return false
        anim.withDuration(durationMs.getSystemScaledDuration().toLong())
            .withEasing(EASE_OUT_QUAD)
            .withInterruptible(true)
            .start()
        return true
    }

    /**
     * Pans the image.
     * @param fn a function that computes the new center of the image
     */
    private fun pan(fn: (PointF, SubsamplingScaleImageView) -> PointF) {
        (pageView as? SubsamplingScaleImageView)?.let { view ->

            val target = fn(view.center ?: return, view)
            view.animateCenter(target)!!
                .withEasing(EASE_OUT_QUAD)
                .withDuration(250)
                .withInterruptible(true)
                .start()
        }
    }

    private fun prepareNonAnimatedImageView() {
        if (pageView is SubsamplingScaleImageView) return
        (pageView as? AppCompatImageView)?.let(::releaseAnimatedDrawable)
        removeView(pageView)

        pageView = if (isWebtoon) {
            WebtoonSubsamplingImageView(context)
        } else {
            PagerSubsamplingImageView(context)
        }.apply {
            setMaxTileSize(minOf(ImageUtil.hardwareBitmapThreshold, 2048))
            setHardwareTilesEnabled(this@ReaderPageImageView.isHardwareAccelerated)
            setDoubleTapZoomStyle(SubsamplingScaleImageView.ZOOM_FOCUS_CENTER)
            setPanLimit(SubsamplingScaleImageView.PAN_LIMIT_INSIDE)
            setMinimumTileDpi(180)
            setOnStateChangedListener(
                object : SubsamplingScaleImageView.OnStateChangedListener {
                    override fun onScaleChanged(newScale: Float, origin: Int) {
                        this@ReaderPageImageView.onScaleChanged(newScale)
                    }

                    override fun onCenterChanged(newCenter: PointF?, origin: Int) {
                        this@ReaderPageImageView.onCenterChanged(newCenter)
                    }
                },
            )
            setOnClickListener { this@ReaderPageImageView.onViewClicked() }
        }
        addView(pageView, MATCH_PARENT, MATCH_PARENT)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            refreshPageRenderEffect()
        }
    }

    private fun SubsamplingScaleImageView.setupZoom(config: Config?) {
        val baseScale = if (this is PagerSubsamplingImageView && isSmartFitEnabled) minScale else scale
        // 5x zoom
        maxScale = baseScale * MAX_ZOOM_SCALE
        val doubleTapMultiplier = config?.doubleTapZoomScale ?: 2f
        setDoubleTapZoomScale((baseScale * doubleTapMultiplier).coerceAtMost(maxScale))

        val lockedRatio = config?.lockedZoomRatio
        val initialScale = if (lockedRatio != null && lockedRatio > 1.01f) {
            (baseScale * lockedRatio).coerceAtMost(maxScale)
        } else {
            baseScale
        }

        when (config?.zoomStartPosition) {
            ZoomStartPosition.LEFT -> setScaleAndCenter(initialScale, PointF(0F, 0F))
            ZoomStartPosition.RIGHT -> setScaleAndCenter(initialScale, PointF(sWidth.toFloat(), 0F))
            ZoomStartPosition.CENTER -> setScaleAndCenter(
                initialScale,
                center ?: PointF(sWidth / 2F, sHeight / 2F),
            )
            null -> {}
        }
    }

    private fun setNonAnimatedImage(
        data: Any,
        config: Config,
    ) = (pageView as? SubsamplingScaleImageView)?.apply {
        val isSmartFit = config.minimumScaleType == SubsamplingScaleImageView.SCALE_TYPE_SMART_FIT
        (this as? PagerSubsamplingImageView)?.isSmartFitEnabled = isSmartFit

        setZoomEnabled(config.enablePinchToZoom)
        setDoubleTapZoomDuration(config.zoomDuration.getSystemScaledDuration())
        setHardwareTilesEnabled(this@ReaderPageImageView.isHardwareAccelerated && config.hardwareTilesEnabled)
        setDecodePriorityBoost(this@ReaderPageImageView.decodePriorityBoost)
        if (isSmartFit) {
            val initialType = if (width > 0 && height > 0 && isReady) {
                ReaderScaleUtil.resolveSmartScaleType(width, height, sWidth, sHeight)
            } else {
                SCALE_TYPE_CENTER_INSIDE
            }
            setMinimumScaleType(initialType)
        } else {
            setMinimumScaleType(config.minimumScaleType)
        }
        setMinimumDpi(1) // Just so that very small image will be fit for initial load
        setCropBorders(config.cropBorders)
        setOnImageEventListener(
            object : SubsamplingScaleImageView.DefaultOnImageEventListener() {
                override fun onReady() {
                    (this@apply as? PagerSubsamplingImageView)?.applySmartScaleIfNeeded()
                    setupZoom(config)
                    if (isVisibleOnScreen()) landscapeZoom(true)
                    this@ReaderPageImageView.dispatchHdrChanged(isHdr)
                    this@ReaderPageImageView.onImageLoaded()
                }

                override fun onImageLoaded() {
                    // When a cached preview triggers onReady() before TilesInitTask finishes,
                    // propagate decoder HDR state once the base tile layer is loaded.
                    this@ReaderPageImageView.dispatchHdrChanged(isHdr)
                }

                override fun onImageLoadError(e: Exception) {
                    this@ReaderPageImageView.dispatchImageLoadError(e)
                }

                override fun onTileLoadError(e: Exception) {
                    this@ReaderPageImageView.onTileLoadError(e)
                }
            },
        )

        when (data) {
            is BitmapDrawable -> {
                val bitmap = data.bitmap
                val precomputed = config.precomputedSmartFitBounds
                if (precomputed != null) {
                    val image = ImageSource.bitmap(bitmap)
                    if (!precomputed.isEmpty) image.region(precomputed)
                    setImage(image)
                    isVisible = true
                } else if (config.webtoonSmartFit) {
                    pendingSmartFit = PendingSmartFit(data, config)
                    scope?.let { activeScope ->
                        smartFitJob = activeScope.launch {
                            val bounds = try {
                                withContext(Dispatchers.Default) {
                                    WebtoonBorderDetector.detectContentBounds(bitmap)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                if (!isActive) return@launch
                                pendingSmartFit = null
                                smartFitJob = null
                                dispatchImageLoadError(t)
                                return@launch
                            }
                            pendingSmartFit = null
                            smartFitJob = null
                            val image = ImageSource.bitmap(bitmap)
                            if (!bounds.isEmpty) image.region(bounds)
                            setImage(image)
                            isVisible = true
                        }
                    }
                } else {
                    setImage(ImageSource.bitmap(bitmap))
                    isVisible = true
                }
            }
            is StreamSource -> {
                val precomputed = config.precomputedSmartFitBounds
                val cachedPreview = if (config.regionDecoderFactory == null) {
                    config.previewKey?.let(ReaderPreviewCache::get)
                } else {
                    null
                }
                val makeImage = {
                    ImageSource.provider(StreamInputProvider { data.open() })
                        .decoderFactory(config.regionDecoderFactory)
                }
                if (precomputed != null) {
                    val image = makeImage()
                    if (!precomputed.isEmpty) {
                        image.region(precomputed)
                        setImage(image)
                    } else if (cachedPreview != null) {
                        image.dimensions(cachedPreview.sourceWidth, cachedPreview.sourceHeight)
                        setImage(image, cachedPreview.bitmap, null)
                    } else {
                        setImage(image)
                    }
                    isVisible = true
                } else if (config.webtoonSmartFit) {
                    pendingSmartFit = PendingSmartFit(data, config)
                    scope?.let { activeScope ->
                        smartFitJob = activeScope.launch {
                            val bounds = try {
                                withContext(Dispatchers.IO) {
                                    data.open().use { stream ->
                                        WebtoonBorderDetector.detectContentBounds(
                                            stream,
                                            config.cropBorders,
                                        )
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                if (!isActive) return@launch
                                pendingSmartFit = null
                                smartFitJob = null
                                dispatchImageLoadError(t)
                                return@launch
                            }
                            pendingSmartFit = null
                            smartFitJob = null
                            val image = makeImage()
                            if (!bounds.isEmpty) {
                                image.region(bounds)
                                setImage(image)
                            } else if (cachedPreview != null) {
                                image.dimensions(cachedPreview.sourceWidth, cachedPreview.sourceHeight)
                                setImage(image, cachedPreview.bitmap, null)
                            } else {
                                setImage(image)
                            }
                            isVisible = true
                        }
                    }
                } else {
                    val image = makeImage()
                    if (cachedPreview != null) {
                        image.dimensions(cachedPreview.sourceWidth, cachedPreview.sourceHeight)
                        setImage(image, cachedPreview.bitmap, null)
                    } else {
                        setImage(image)
                    }
                    isVisible = true
                }
            }
            is BufferedSource -> {
                // Preserve original pixels for zoom, even for short webtoon pages. A fixed Coil
                // viewport bitmap cannot recover details when its RecyclerView parent is scaled.
                val precomputed = config.precomputedSmartFitBounds
                if (precomputed != null) {
                    val image = ImageSource.inputStream(data.inputStream())
                    if (!precomputed.isEmpty) image.region(precomputed)
                    setImage(image)
                    isVisible = true
                } else if (config.webtoonSmartFit) {
                    pendingSmartFit = PendingSmartFit(data, config)
                    scope?.let { activeScope ->
                        smartFitJob = activeScope.launch {
                            val bounds = try {
                                withContext(Dispatchers.IO) {
                                    WebtoonBorderDetector.detectContentBounds(
                                        data.peek().inputStream(),
                                        config.cropBorders,
                                    )
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                if (!isActive) return@launch
                                pendingSmartFit = null
                                smartFitJob = null
                                dispatchImageLoadError(t)
                                return@launch
                            }
                            pendingSmartFit = null
                            smartFitJob = null
                            val image = ImageSource.inputStream(data.inputStream())
                            if (!bounds.isEmpty) image.region(bounds)
                            setImage(image)
                            isVisible = true
                        }
                    }
                } else {
                    setImage(ImageSource.inputStream(data.inputStream()))
                    isVisible = true
                }
            }
            else -> {
                throw IllegalArgumentException("Not implemented for class ${data::class.simpleName}")
            }
        }
    }

    private fun prepareAnimatedImageView() {
        boundAnalysisKey = null
        boundPageColorStats = null
        isHdrPage = false
        if (pageView is AppCompatImageView) return
        (pageView as? SubsamplingScaleImageView)?.recycle()
        removeView(pageView)

        pageView = if (isWebtoon) {
            AppCompatImageView(context)
        } else {
            PhotoView(context)
        }.apply {
            adjustViewBounds = true

            if (this is PhotoView) {
                setScaleLevels(1F, 2F, MAX_ZOOM_SCALE)
                // Force 2 scale levels on double tap
                setOnDoubleTapListener(
                    object : GestureDetector.SimpleOnGestureListener() {
                        override fun onDoubleTap(e: MotionEvent): Boolean {
                            if (scale > 1F) {
                                setScale(1F, e.x, e.y, true)
                            } else {
                                setScale(2F, e.x, e.y, true)
                            }
                            return true
                        }

                        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                            this@ReaderPageImageView.onViewClicked()
                            return super.onSingleTapConfirmed(e)
                        }
                    },
                )
                setOnScaleChangeListener { _, _, _ ->
                    this@ReaderPageImageView.onScaleChanged(scale)
                }
            }
        }
        addView(pageView, MATCH_PARENT, MATCH_PARENT)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            refreshPageRenderEffect()
        }
    }

    private fun setAnimatedImage(
        data: Any,
        config: Config,
    ) = (pageView as? AppCompatImageView)?.apply {
        if (this is PhotoView) {
            setZoomTransitionDuration(config.zoomDuration.getSystemScaledDuration())
            isZoomable = config.enablePinchToZoom
        }

        if (drawable !== data) {
            releaseAnimatedDrawable(this)
        }
        this@ReaderPageImageView.pendingAnimatedImage = PendingSmartFit(data, config)
        val requestData = if (data is BufferedSource) data.peek() else data
        val request = ImageRequest.Builder(context)
            .data(requestData)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .target(
                onSuccess = { result ->
                    this@ReaderPageImageView.pendingAnimatedImage = null
                    this@ReaderPageImageView.coilDisposable = null
                    val newDrawable = result.asDrawable(context.resources)
                    if (drawable !== newDrawable) {
                        releaseAnimatedDrawable(this)
                    }
                    setImageDrawable(newDrawable)
                    if (this@ReaderPageImageView.isInViewport) {
                        (newDrawable as? Animatable)?.start()
                    }
                    isVisible = true
                    this@ReaderPageImageView.dispatchHdrChanged(
                        (newDrawable as? AnimatedNativeDrawable)?.isHdr == true,
                    )
                    this@ReaderPageImageView.onImageLoaded()
                },
                onError = {
                    this@ReaderPageImageView.pendingAnimatedImage = null
                    this@ReaderPageImageView.coilDisposable = null
                    this@ReaderPageImageView.dispatchHdrChanged(false)
                    this@ReaderPageImageView.dispatchImageLoadError(null)
                },
            )
            .crossfade(false)
            .build()
        val disposable = context.imageLoader.enqueue(request)
        if (this@ReaderPageImageView.pendingAnimatedImage != null) {
            coilDisposable = disposable
        }
    }

    private fun Int.getSystemScaledDuration(): Int {
        return (this * context.animatorDurationScale).toInt().coerceAtLeast(1)
    }

    /**
     * All of the config except [zoomDuration] will only be used for non-animated image.
     */
    data class Config(
        val zoomDuration: Int,
        val minimumScaleType: Int = SCALE_TYPE_CENTER_INSIDE,
        val cropBorders: Boolean = false,
        val webtoonSmartFit: Boolean = false,
        val zoomStartPosition: ZoomStartPosition = ZoomStartPosition.CENTER,
        val landscapeZoom: Boolean = false,
        val enablePinchToZoom: Boolean = true,
        val precomputedSmartFitBounds: Rect? = null,
        val regionDecoderFactory: (() -> ImageRegionDecoder)? = null,
        val lockedZoomRatio: Float? = null,
        val hardwareTilesEnabled: Boolean = true,
        val previewKey: String? = null,
        val doubleTapZoomScale: Float = 2f,
    )

    private class StreamSource(val open: () -> InputStream)

    private data class PendingSmartFit(
        val data: Any,
        val config: Config,
    )

    enum class ZoomStartPosition {
        LEFT,
        CENTER,
        RIGHT,
    }

    fun getImageView(): View? = pageView
}

internal fun Throwable?.hasFileNotFoundCause(): Boolean {
    var current = this
    var depth = 0
    while (current != null && depth < 8) {
        if (current is java.io.FileNotFoundException) return true
        current = current.cause
        depth++
    }
    return false
}

private const val MAX_ZOOM_SCALE = 5F

/**
 * Result of a holder's page-image preprocessing (dual-page split / rotate-to-fit).
 * [Decoded] lets those operations hand a bitmap directly to the image view, skipping the
 * historical JPEG q=100 re-encode plus second decode round trip; [Encoded] is the untouched
 * (or re-encoded fallback) byte stream.
 */
internal sealed interface ProcessedPageImage {
    data class Streamed(
        val streamFn: () -> InputStream,
        val regionDecoderFactory: (() -> ImageRegionDecoder)? = null,
    ) : ProcessedPageImage

    data class Encoded(val source: BufferedSource) : ProcessedPageImage
    data class Decoded(val bitmap: android.graphics.Bitmap) : ProcessedPageImage
}
