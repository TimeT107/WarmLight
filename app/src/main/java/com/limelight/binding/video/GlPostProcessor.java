package com.limelight.binding.video;

import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Optional GPU post-processing stage between MediaCodec and the display surface.
 * It performs a local upscale with sharpening ("super resolution") and, optionally,
 * simple temporal blending to generate an intermediate frame.
 */
public class GlPostProcessor {
    private static final String TAG = "GlPostProcessor";
    private static final long MID_FRAME_DELAY_MS = 8;

    private static final float[] QUAD_VERTICES = {
            -1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f
    };
    private static final float[] QUAD_TEX_COORDS = {
            0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f
    };

    private final HandlerThread handlerThread;
    private final Handler handler;
    private final FloatBuffer vertexBuffer;
    private final FloatBuffer texCoordBuffer;
    private final SurfaceHolder targetHolder;

    private volatile boolean valid;
    private volatile boolean released;
    private volatile Surface inputSurface;

    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;

    private SurfaceTexture surfaceTexture;
    private int oesTexture;
    private int copyProgram;
    private int sharpenProgram;
    private int blendProgram;

    private final int streamWidth;
    private final int streamHeight;
    private final boolean superResolution;
    private final boolean frameInterpolation;

    private int prevTexture;
    private int prevFbo;
    private boolean prevValid;
    private long frameCount;

    private final float[] stMatrix = new float[16];
    private long frameIntervalNanos = 16666666L;

    private final Runnable midFrameRunnable = new Runnable() {
        @Override
        public void run() {
            drawBlendFrame();
        }
    };

    public GlPostProcessor(SurfaceHolder targetHolder, int streamWidth, int streamHeight,
                           boolean superResolution, boolean frameInterpolation) {
        this.targetHolder = targetHolder;
        this.streamWidth = Math.max(2, streamWidth);
        this.streamHeight = Math.max(2, streamHeight);
        this.superResolution = superResolution;
        this.frameInterpolation = frameInterpolation;

        vertexBuffer = createFloatBuffer(QUAD_VERTICES);
        texCoordBuffer = createFloatBuffer(QUAD_TEX_COORDS);

        handlerThread = new HandlerThread("GlPostProcessor");
        handlerThread.start();
        handler = new Handler(handlerThread.getLooper());

        final CountDownLatch latch = new CountDownLatch(1);
        handler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    initGl();
                    valid = true;
                } catch (Throwable e) {
                    Log.e(TAG, "GL post processor init failed", e);
                    valid = false;
                    releaseGl();
                } finally {
                    latch.countDown();
                }
            }
        });

        try {
            latch.await(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public boolean isValid() {
        return valid && !released && inputSurface != null;
    }

    public Surface getInputSurface() {
        return inputSurface;
    }

    public void setFrameIntervalNanos(long intervalNanos) {
        if (intervalNanos > 0) {
            this.frameIntervalNanos = intervalNanos;
        }
    }

    public void release() {
        if (released) {
            return;
        }
        released = true;
        handler.post(new Runnable() {
            @Override
            public void run() {
                releaseGl();
                handlerThread.quitSafely();
            }
        });
    }

    private static FloatBuffer createFloatBuffer(float[] data) {
        FloatBuffer buffer = ByteBuffer.allocateDirect(data.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        buffer.put(data);
        buffer.position(0);
        return buffer;
    }

    private void initGl() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            throw new RuntimeException("eglGetDisplay failed");
        }

        int[] version = new int[2];
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            throw new RuntimeException("eglInitialize failed");
        }

        int[] configAttributes = {
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_NONE
        };
        EGLConfig[] configs = new EGLConfig[1];
        int[] numConfigs = new int[1];
        if (!EGL14.eglChooseConfig(eglDisplay, configAttributes, 0,
                configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
            throw new RuntimeException("eglChooseConfig failed");
        }

        Surface surface = targetHolder.getSurface();
        if (surface == null || !surface.isValid()) {
            throw new RuntimeException("render target surface is not valid");
        }

        int[] surfaceAttributes = {EGL14.EGL_NONE};
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], surface,
                surfaceAttributes, 0);
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            throw new RuntimeException("eglCreateWindowSurface failed");
        }

        int[] contextAttributes = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE};
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT,
                contextAttributes, 0);
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            throw new RuntimeException("eglCreateContext failed");
        }

        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw new RuntimeException("eglMakeCurrent failed");
        }

        int[] textureIds = new int[1];
        GLES20.glGenTextures(1, textureIds, 0);
        oesTexture = textureIds[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexture);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

        surfaceTexture = new SurfaceTexture(oesTexture);
        surfaceTexture.setDefaultBufferSize(streamWidth, streamHeight);
        surfaceTexture.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() {
            @Override
            public void onFrameAvailable(SurfaceTexture st) {
                handleFrameAvailable();
            }
        }, handler);

        inputSurface = new Surface(surfaceTexture);

        copyProgram = createProgram(COPY_FRAGMENT_SHADER);
        sharpenProgram = createProgram(SHARPEN_FRAGMENT_SHADER);
        blendProgram = createProgram(BLEND_FRAGMENT_SHADER);

        if (frameInterpolation) {
            createPreviousFrameTarget();
        }

        Log.i(TAG, "GL post processor ready: " + streamWidth + "x" + streamHeight
                + " sr=" + superResolution + " fi=" + frameInterpolation);
    }

    private void handleFrameAvailable() {
        if (released || surfaceTexture == null) {
            return;
        }
        handler.removeCallbacks(midFrameRunnable);

        try {
            // Keep the last frame around before SurfaceTexture is updated.
            if (frameInterpolation && frameCount > 0 && prevValid) {
                copyCurrentOesToPrevious();
            }

            surfaceTexture.updateTexImage();
            surfaceTexture.getTransformMatrix(stMatrix);
            drawCurrentFrame();

            frameCount++;
            if (frameInterpolation && prevValid) {
                handler.postDelayed(midFrameRunnable, MID_FRAME_DELAY_MS);
            }
        } catch (Throwable e) {
            Log.e(TAG, "frame processing failed", e);
        }
    }

    private void drawCurrentFrame() {
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext);
        int[] size = getSurfaceSize();
        GLES20.glViewport(0, 0, size[0], size[1]);
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);

        GLES20.glUseProgram(superResolution ? sharpenProgram : copyProgram);
        bindCommonAttributes(superResolution ? sharpenProgram : copyProgram);

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexture);
        int texLoc = GLES20.glGetUniformLocation(
                superResolution ? sharpenProgram : copyProgram, "uTexture");
        GLES20.glUniform1i(texLoc, 0);

        if (superResolution) {
            GLES20.glUniform2f(GLES20.glGetUniformLocation(sharpenProgram, "uTexel"),
                    1f / streamWidth, 1f / streamHeight);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(sharpenProgram, "uSharp"), 0.16f);
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        EGL14.eglSwapBuffers(eglDisplay, eglSurface);
    }

    private void copyCurrentOesToPrevious() {
        if (!frameInterpolation) {
            return;
        }
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo);
        GLES20.glViewport(0, 0, streamWidth, streamHeight);
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);

        GLES20.glUseProgram(copyProgram);
        bindCommonAttributes(copyProgram);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexture);
        GLES20.glUniform1i(GLES20.glGetUniformLocation(copyProgram, "uTexture"), 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        prevValid = !frameInterpolationFailed;
    }

    private void drawBlendFrame() {
        if (!frameInterpolation || !prevValid || released) {
            return;
        }
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext);
        int[] size = getSurfaceSize();
        GLES20.glViewport(0, 0, size[0], size[1]);
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);

        GLES20.glUseProgram(blendProgram);
        bindCommonAttributes(blendProgram);

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexture);
        GLES20.glUniform1i(GLES20.glGetUniformLocation(blendProgram, "uTexture"), 0);

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, prevTexture);
        GLES20.glUniform1i(GLES20.glGetUniformLocation(blendProgram, "uPrev"), 1);

        GLES20.glUniform1f(GLES20.glGetUniformLocation(blendProgram, "uMix"), 0.5f);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        EGL14.eglSwapBuffers(eglDisplay, eglSurface);
    }

    private void createPreviousFrameTarget() {
        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        prevTexture = textures[0];
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, prevTexture);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                streamWidth, streamHeight, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

        int[] framebuffers = new int[1];
        GLES20.glGenFramebuffers(1, framebuffers, 0);
        prevFbo = framebuffers[0];
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, prevTexture, 0);
        if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
                != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            Log.w(TAG, "previous frame FBO is incomplete");
            frameInterpolationFailed = true;
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    private volatile boolean frameInterpolationFailed;

    private void bindCommonAttributes(int program) {
        int positionLoc = GLES20.glGetAttribLocation(program, "aPosition");
        int texCoordLoc = GLES20.glGetAttribLocation(program, "aTexCoord");
        GLES20.glVertexAttribPointer(positionLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer);
        GLES20.glEnableVertexAttribArray(positionLoc);
        GLES20.glVertexAttribPointer(texCoordLoc, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer);
        GLES20.glEnableVertexAttribArray(texCoordLoc);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uSTMatrix"),
                1, false, stMatrix, 0);
    }

    private int[] getSurfaceSize() {
        int[] width = new int[1];
        int[] height = new int[1];
        EGL14.eglQuerySurface(eglDisplay, eglSurface, EGL14.EGL_WIDTH, width, 0);
        EGL14.eglQuerySurface(eglDisplay, eglSurface, EGL14.EGL_HEIGHT, height, 0);
        return new int[]{Math.max(1, width[0]), Math.max(1, height[0])};
    }

    private int createProgram(String fragmentShader) {
        int vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fragShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader);
        int program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vertexShader);
        GLES20.glAttachShader(program, fragShader);
        GLES20.glLinkProgram(program);
        int[] status = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] != GLES20.GL_TRUE) {
            throw new RuntimeException("program link failed: "
                    + GLES20.glGetProgramInfoLog(program));
        }
        GLES20.glDeleteShader(vertexShader);
        GLES20.glDeleteShader(fragShader);
        return program;
    }

    private int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] != GLES20.GL_TRUE) {
            throw new RuntimeException("shader compile failed: "
                    + GLES20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private void releaseGl() {
        handler.removeCallbacks(midFrameRunnable);
        if (inputSurface != null) {
            inputSurface.release();
            inputSurface = null;
        }
        if (surfaceTexture != null) {
            surfaceTexture.release();
            surfaceTexture = null;
        }
        if (prevTexture != 0) {
            GLES20.glDeleteTextures(1, new int[]{prevTexture}, 0);
            prevTexture = 0;
        }
        if (prevFbo != 0) {
            GLES20.glDeleteFramebuffers(1, new int[]{prevFbo}, 0);
            prevFbo = 0;
        }
        if (oesTexture != 0) {
            GLES20.glDeleteTextures(1, new int[]{oesTexture}, 0);
            oesTexture = 0;
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface);
                eglSurface = EGL14.EGL_NO_SURFACE;
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext);
                eglContext = EGL14.EGL_NO_CONTEXT;
            }
            EGL14.eglTerminate(eglDisplay);
            eglDisplay = EGL14.EGL_NO_DISPLAY;
        }
        valid = false;
    }

    private static final String VERTEX_SHADER =
            "attribute vec4 aPosition;\n" +
            "attribute vec4 aTexCoord;\n" +
            "uniform mat4 uSTMatrix;\n" +
            "varying vec2 vTexOes;\n" +
            "varying vec2 vTex2D;\n" +
            "void main() {\n" +
            "  gl_Position = aPosition;\n" +
            "  vTexOes = (uSTMatrix * aTexCoord).xy;\n" +
            "  vTex2D = aTexCoord.xy;\n" +
            "}\n";

    private static final String COPY_FRAGMENT_SHADER =
            "#extension GL_OES_EGL_image_external : require\n" +
            "precision mediump float;\n" +
            "varying vec2 vTexOes;\n" +
            "uniform samplerExternalOES uTexture;\n" +
            "void main() {\n" +
            "  gl_FragColor = texture2D(uTexture, vTexOes);\n" +
            "}\n";

    private static final String SHARPEN_FRAGMENT_SHADER =
            "#extension GL_OES_EGL_image_external : require\n" +
            "precision mediump float;\n" +
            "varying vec2 vTexOes;\n" +
            "uniform samplerExternalOES uTexture;\n" +
            "uniform vec2 uTexel;\n" +
            "uniform float uSharp;\n" +
            "void main() {\n" +
            "  vec4 c = texture2D(uTexture, vTexOes);\n" +
            "  vec4 n = texture2D(uTexture, vTexOes + vec2(0.0, uTexel.y));\n" +
            "  vec4 s = texture2D(uTexture, vTexOes - vec2(0.0, uTexel.y));\n" +
            "  vec4 e = texture2D(uTexture, vTexOes + vec2(uTexel.x, 0.0));\n" +
            "  vec4 w = texture2D(uTexture, vTexOes - vec2(uTexel.x, 0.0));\n" +
            "  vec4 sharpened = c * (1.0 + 4.0 * uSharp) - (n + s + e + w) * uSharp;\n" +
            "  gl_FragColor = vec4(clamp(sharpened.rgb, 0.0, 1.0), c.a);\n" +
            "}\n";

    private static final String BLEND_FRAGMENT_SHADER =
            "#extension GL_OES_EGL_image_external : require\n" +
            "precision mediump float;\n" +
            "varying vec2 vTexOes;\n" +
            "varying vec2 vTex2D;\n" +
            "uniform samplerExternalOES uTexture;\n" +
            "uniform sampler2D uPrev;\n" +
            "uniform float uMix;\n" +
            "void main() {\n" +
            "  vec4 currentFrame = texture2D(uTexture, vTexOes);\n" +
            "  vec4 previousFrame = texture2D(uPrev, vTex2D);\n" +
            "  gl_FragColor = mix(previousFrame, currentFrame, uMix);\n" +
            "}\n";
}
