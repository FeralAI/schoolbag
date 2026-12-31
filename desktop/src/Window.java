package io.github.seandettmann.schoolbag;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import io.github.seandettmann.schoolbag.core.Backdrops;
import io.github.seandettmann.schoolbag.core.Hud;
import io.github.seandettmann.schoolbag.core.Ink;
import io.github.seandettmann.schoolbag.core.Painter;

/** The bottom screen as a window over a whole X screen: the page is drawn at its own size, and X scales it to fit. */
public final class Window extends HudPresenter {
    private final Frame frame = new Frame("Schoolbag");
    private final File art;
    // the page, and a floor (a painter keeps to the image it was made with)
    private BufferedImage page, ground;
    private Graphics2D pageG, groundG;
    private Painter painter, groundPainter;
    private final Map<String, BufferedImage> floors = new HashMap<>();
    private final Map<Runnable, Timer> timers = new HashMap<>();
    private VolatileImage sent;
    private boolean asked;

    Window(File art) {
        this.art = art;
        frame.setUndecorated(true);
        frame.setFocusableWindowState(false);
        frame.setIgnoreRepaint(true);
        frame.setBackground(Color.BLACK);
        frame.setBounds(frame.getGraphicsConfiguration().getBounds());
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { pointer(DOWN, e); }
            @Override public void mouseDragged(MouseEvent e) { pointer(MOVE, e); }
            @Override public void mouseReleased(MouseEvent e) { pointer(UP, e); }
        };
        frame.addMouseListener(mouse);
        frame.addMouseMotionListener(mouse);
    }

    private void pointer(int type, MouseEvent e) { finger(type, -2, e.getX(), e.getY(), e.getWhen()); }

    void open() {
        frame.setVisible(true);
        X11Touches.start(frame, this);
        frame.createBufferStrategy(2);
        invalidate();
    }

    @Override void post(Runnable r) { SwingUtilities.invokeLater(r); }

    @Override void postDelayed(Runnable r, long ms) {
        Timer t = timers.computeIfAbsent(r, k -> new Timer(0, e -> r.run()));
        t.setRepeats(false);
        t.setInitialDelay((int) Math.min(Integer.MAX_VALUE, ms + 1));   // never early on the wall clock
        t.restart();
    }

    @Override void removeCallbacks(Runnable r) { if (timers.containsKey(r)) timers.get(r).stop(); }

    @Override void invalidate() {
        if (asked || !frame.isVisible()) return;
        asked = true;
        post(() -> { asked = false; draw(); });
    }

    /** Makes the images and their painters for a page of this width, if it isn't the one they are for. */
    private void fit(int width) {
        if (page != null && page.getWidth() == width) return;
        page = new BufferedImage(width, Ink.H, BufferedImage.TYPE_INT_RGB);
        ground = new BufferedImage(width + 2 * MARGIN, Ink.H + 2 * MARGIN, BufferedImage.TYPE_INT_RGB);
        pageG = page.createGraphics();
        groundG = ground.createGraphics();
        floors.clear();
        try {   // outside the package, so made by name, as the checks do
            var painters = Class.forName("DesktopPainter").getConstructor(File.class, Graphics2D.class);
            painter = (Painter) painters.newInstance(art, pageG);
            groundPainter = (Painter) painters.newInstance(art, groundG);
        } catch (ReflectiveOperationException e) { e.printStackTrace(); System.exit(1); }   // no art, or not all of it
    }

    private void draw() {
        long t0 = System.nanoTime(), now = System.currentTimeMillis();
        int w = frame.getWidth(), h = frame.getHeight();
        beginFrame(w, h, now);
        fit(Hud.right - Hud.left);
        Graphics2D g = pageG;
        String under = fade.previous(now);
        if (under != null) {
            g.drawImage(floor(under), shift[0] - MARGIN, shift[1] - MARGIN, null);
            g.setComposite(AlphaComposite.SrcOver.derive(fade.alpha(now)));
        }
        g.drawImage(floor(fade.current()), shift[0] - MARGIN, shift[1] - MARGIN, null);
        g.setComposite(AlphaComposite.SrcOver);
        floors.keySet().removeIf(k -> !k.equals(fade.current()) && !k.equals(under));
        AffineTransform still = g.getTransform();
        g.translate(shift[0] - Hud.left, shift[1]);
        Hud.draw(painter, state, ui, words, now, false);
        g.setTransform(still);
        if (gamma.active()) {
            int[] px = page.getRGB(0, 0, page.getWidth(), page.getHeight(), null, 0, page.getWidth());
            gamma.apply(px, px.length);
            page.setRGB(0, 0, page.getWidth(), page.getHeight(), px, 0, page.getWidth());
        }
        show(w, h);
        endFrame(w, h, now, System.nanoTime() - t0, System.currentTimeMillis());   // drawing takes a good part of the wait
    }

    /** The page goes to X at its own size and is scaled there, on the GPU. */
    private void show(int w, int h) {
        GraphicsConfiguration c = frame.getGraphicsConfiguration();
        if (sent == null || sent.getWidth() != page.getWidth() || sent.getHeight() != page.getHeight() || sent.validate(c) == VolatileImage.IMAGE_INCOMPATIBLE)
            sent = c.createCompatibleVolatileImage(page.getWidth(), page.getHeight());
        Graphics2D s = sent.createGraphics();
        s.drawImage(page, 0, 0, null);
        s.dispose();
        Graphics2D g = (Graphics2D) frame.getBufferStrategy().getDrawGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(Color.BLACK);   // beside the page, on a screen of another shape
        g.fillRect(0, 0, w, h);
        g.drawImage(sent, Math.round(ox + Hud.left * scale), Math.round(oy), Math.round(page.getWidth() * scale), Math.round(page.getHeight() * scale), null);
        g.dispose();
        frame.getBufferStrategy().show();
        Toolkit.getDefaultToolkit().sync();
    }

    private BufferedImage floor(String look) {
        return floors.computeIfAbsent(look, k -> {
            groundG.setColor(new Color(Backdrops.fill(Backdrops.mode(ui))));
            groundG.fillRect(0, 0, ground.getWidth(), ground.getHeight());
            Backdrops.draw(groundPainter, look, 0, 0, ground.getWidth(), ground.getHeight());
            BufferedImage b = new BufferedImage(ground.getWidth(), ground.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = b.createGraphics();
            g.drawImage(ground, 0, 0, null);
            g.dispose();
            return b;
        });
    }
}
