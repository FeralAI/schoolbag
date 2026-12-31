package io.github.seandettmann.schoolbag;

import java.awt.Frame;
import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import sun.awt.AWTAccessor;
import sun.awt.X11.XBaseWindow;

import static java.lang.foreign.ValueLayout.*;

/**
 * The touchscreen, read as touches and not as mouse clicks: a click is one finger only, and a touch turned into a click
 * shows the mouse cursor. Java has no touch events, so they come from X itself (XInput 2.2), on a connection and thread
 * of their own. X sends them only to a window that listens for the mouse too. An X server that makes the first finger a
 * mouse (gamescope's doesn't) sends that one to the window as clicks.
 */
final class X11Touches {
    private static final int GENERIC = 35, BEGIN = 18, UPDATE = 19, END = 20;   // X.h, XI2.h

    static void start(Frame frame, HudPresenter presenter) {
        Object peer = AWTAccessor.getComponentAccessor().getPeer(frame);
        long window = ((XBaseWindow) peer).getWindow();
        Thread t = new Thread(() -> {
            try { listen(window, presenter); } catch (Throwable e) { System.out.println("no touch, only a mouse: " + e); }
        }, "schoolbag-touch");
        t.setDaemon(true);
        t.start();
    }

    private static void listen(long window, HudPresenter presenter) throws Throwable {
        try (Arena a = Arena.ofConfined()) {
            SymbolLookup x = SymbolLookup.libraryLookup("libX11.so.6", a), xi = SymbolLookup.libraryLookup("libXi.so.6", a);
            MethodHandle next = call(x, "XNextEvent", JAVA_INT, ADDRESS, ADDRESS), data = call(x, "XGetEventData", JAVA_INT, ADDRESS, ADDRESS),
                    free = call(x, "XFreeEventData", JAVA_INT, ADDRESS, ADDRESS);
            MemorySegment d = (MemorySegment) call(x, "XOpenDisplay", ADDRESS, ADDRESS).invoke(MemorySegment.NULL);
            if (d.address() == 0) throw new IllegalStateException("no display");
            MemorySegment major = a.allocate(JAVA_INT), minor = a.allocate(JAVA_INT), bits = a.allocate(4), mask = a.allocate(16, 8), event = a.allocate(192, 8);
            major.set(JAVA_INT, 0, 2);
            minor.set(JAVA_INT, 0, 2);
            if ((int) call(xi, "XIQueryVersion", JAVA_INT, ADDRESS, ADDRESS, ADDRESS).invoke(d, major, minor) != 0) throw new IllegalStateException("XInput is older than 2.2");
            bits.set(JAVA_BYTE, 2, (byte) (1 << BEGIN - 16 | 1 << UPDATE - 16 | 1 << END - 16));
            mask.set(JAVA_INT, 0, 1);   // XIAllMasterDevices
            mask.set(JAVA_INT, 4, 4);
            mask.set(ADDRESS, 8, bits);
            call(xi, "XISelectEvents", JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS, JAVA_INT).invoke(d, window, mask, 1);
            while (true) {
                next.invoke(d, event);
                if (event.get(JAVA_INT, 0) != GENERIC || (int) data.invoke(d, event) == 0) continue;
                MemorySegment e = event.get(ADDRESS, 48).reinterpret(120);   // XIDeviceEvent
                int kind = e.get(JAVA_INT, 36), finger = e.get(JAVA_INT, 56);
                float px = (float) e.get(JAVA_DOUBLE, 104), py = (float) e.get(JAVA_DOUBLE, 112);
                long when = System.currentTimeMillis();
                free.invoke(d, event);
                presenter.post(() -> presenter.finger(kind == BEGIN ? HudPresenter.DOWN : kind == END ? HudPresenter.UP : HudPresenter.MOVE, finger, px, py, when));
            }
        }
    }

    private static MethodHandle call(SymbolLookup lib, String name, MemoryLayout back, MemoryLayout... args) {
        return Linker.nativeLinker().downcallHandle(lib.find(name).orElseThrow(), FunctionDescriptor.of(back, args));
    }
}
