package com.clgexam.client.util;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HMODULE;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.platform.win32.WinUser.HHOOK;
import com.sun.jna.platform.win32.WinUser.KBDLLHOOKSTRUCT;
import com.sun.jna.platform.win32.WinUser.LowLevelKeyboardProc;

public class WindowsLockdownHelper {

    private static HHOOK hhk;
    private static LowLevelKeyboardProc keyboardHook;
    private static Thread hookThread;
    private static boolean active = false;

    public static synchronized void installHook() {
        if (active) return;
        if (!System.getProperty("os.name").toLowerCase().contains("win")) {
            return;
        }

        active = true;
        keyboardHook = new LowLevelKeyboardProc() {
            @Override
            public LRESULT callback(int nCode, WPARAM wParam, KBDLLHOOKSTRUCT info) {
                if (nCode >= 0) {
                    int vkCode = info.vkCode;
                    boolean altDown = (info.flags & 0x20) != 0;

                    // 1. Block Left/Right Windows keys (0x5B, 0x5C)
                    if (vkCode == 0x5B || vkCode == 0x5C) {
                        return new LRESULT(1);
                    }

                    // 2. Block Alt+Tab (Alt down + Tab key 0x09)
                    if (vkCode == 0x09 && altDown) {
                        return new LRESULT(1);
                    }

                    // 3. Block Alt+F4 (Alt down + F4 key 0x73)
                    if (vkCode == 0x73 && altDown) {
                        return new LRESULT(1);
                    }

                    // 4. Block Alt+Esc (0x1B + altDown)
                    if (vkCode == 0x1B && altDown) {
                        return new LRESULT(1);
                    }

                    // 5. Block Ctrl+Esc (Ctrl state check via GetAsyncKeyState)
                    short ctrlState = User32.INSTANCE.GetAsyncKeyState(0x11); // 0x11 is VK_CONTROL
                    if (vkCode == 0x1B && (ctrlState & 0x8000) != 0) {
                        return new LRESULT(1);
                    }
                }
                Pointer ptr = info.getPointer();
                long peer = Pointer.nativeValue(ptr);
                return User32.INSTANCE.CallNextHookEx(hhk, nCode, wParam, new LPARAM(peer));
            }
        };

        hookThread = new Thread(() -> {
            HMODULE hMod = Kernel32.INSTANCE.GetModuleHandle(null);
            hhk = User32.INSTANCE.SetWindowsHookEx(WinUser.WH_KEYBOARD_LL, keyboardHook, hMod, 0);
            if (hhk == null) {
                System.err.println("Failed to install low-level keyboard hook.");
                return;
            }
            System.out.println("Windows low-level keyboard hook installed.");

            WinUser.MSG msg = new WinUser.MSG();
            while (active) {
                int result = User32.INSTANCE.GetMessage(msg, null, 0, 0);
                if (result != 0) {
                    User32.INSTANCE.TranslateMessage(msg);
                    User32.INSTANCE.DispatchMessage(msg);
                }
            }
        }, "WindowsHookThread");
        hookThread.setDaemon(true);
        hookThread.start();
    }

    public static synchronized void uninstallHook() {
        if (!active) return;
        active = false;
        if (hhk != null) {
            User32.INSTANCE.UnhookWindowsHookEx(hhk);
            hhk = null;
        }
        System.out.println("Windows low-level keyboard hook uninstalled.");
    }
}
