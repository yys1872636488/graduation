"""
诊断验证流程中的 Illegal instruction，定位崩溃模块。

用法：
    venv/Scripts/python.exe scripts/diagnose_val.py
"""
import ctypes
import ctypes.wintypes as wintypes
import os

EXCEPTION_ILLEGAL_INSTRUCTION = 0xC000001D
EXCEPTION_CONTINUE_SEARCH = 0
MAX_PATH = 260

kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
kernel32.GetModuleHandleExW.argtypes = [
    wintypes.DWORD, wintypes.LPCWSTR, ctypes.POINTER(wintypes.HMODULE)]
kernel32.GetModuleHandleExW.restype = wintypes.BOOL
kernel32.GetModuleFileNameW.argtypes = [
    wintypes.HMODULE, wintypes.LPWSTR, wintypes.DWORD]
kernel32.GetModuleFileNameW.restype = wintypes.DWORD

FROM_ADDRESS = 0x00000004
UNCHANGED_REFCOUNT = 0x00000002


def module_of(address: int) -> str:
    handle = wintypes.HMODULE()
    ok = kernel32.GetModuleHandleExW(
        FROM_ADDRESS | UNCHANGED_REFCOUNT,
        ctypes.cast(address, wintypes.LPCWSTR),
        ctypes.byref(handle),
    )
    if not ok:
        return "<unknown>"
    buffer = ctypes.create_unicode_buffer(MAX_PATH)
    kernel32.GetModuleFileNameW(handle, buffer, MAX_PATH)
    return buffer.value


class EXCEPTION_RECORD(ctypes.Structure):
    _fields_ = [
        ("ExceptionCode", wintypes.DWORD),
        ("ExceptionFlags", wintypes.DWORD),
        ("ExceptionRecord", ctypes.c_void_p),
        ("ExceptionAddress", ctypes.c_void_p),
        ("NumberParameters", wintypes.DWORD),
        ("ExceptionInformation", ctypes.c_void_p * 15),
    ]


class EXCEPTION_POINTERS(ctypes.Structure):
    _fields_ = [
        ("ExceptionRecord", ctypes.POINTER(EXCEPTION_RECORD)),
        ("ContextRecord", ctypes.c_void_p),
    ]


def handle_exception(info):
    record = info.contents.ExceptionRecord.contents
    if record.ExceptionCode != EXCEPTION_ILLEGAL_INSTRUCTION:
        return EXCEPTION_CONTINUE_SEARCH
    address = ctypes.cast(record.ExceptionAddress, ctypes.c_void_p).value
    os.write(1, f"ILLEGAL module={module_of(address)}\n".encode("utf-8", "replace"))
    os._exit(99)


handler = ctypes.WINFUNCTYPE(ctypes.c_long, ctypes.POINTER(EXCEPTION_POINTERS))(handle_exception)
kernel32.AddVectoredExceptionHandler(1, handler)

import traceback  # noqa: E402

import torch  # noqa: E402
from ultralytics import YOLO  # noqa: E402

DATA = "../datasets/7-defect/fabricdd/data.local.yaml"
try:
    print("start val", flush=True)
    model = YOLO("../runs/fabric-defect/weights/best.pt")
    # 验证指标不依赖 loss，先禁用 criterion，排查是否 loss 中的 GEMM 导致崩溃
    model.model.init_criterion = lambda: None
    metrics = model.val(
        data=DATA, split="test", imgsz=640, device=0, verbose=False, plots=False
    )
    print("val ok", metrics.box.map50, metrics.box.map, flush=True)
except Exception:
    traceback.print_exc()