"""
诊断 CUDA 矩阵乘法触发 Illegal instruction (0xC000001D) 时崩溃的模块。

用法：
    venv/Scripts/python.exe scripts/diagnose_sigill.py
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

GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS = 0x00000004
GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT = 0x00000002


def module_of(address: int) -> str:
    handle = wintypes.HMODULE()
    ok = kernel32.GetModuleHandleExW(
        GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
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
    message = f"ILLEGAL_INSTRUCTION address={address:#x} module={module_of(address)}\n"
    os.write(1, message.encode("utf-8", "replace"))
    os._exit(99)


handler = ctypes.WINFUNCTYPE(ctypes.c_long, ctypes.POINTER(EXCEPTION_POINTERS))(handle_exception)
kernel32.AddVectoredExceptionHandler(1, handler)

import torch  # noqa: E402

print("torch", torch.__version__, "cuda", torch.version.cuda, flush=True)
a = torch.randn(256, 256, device="cuda")
b = a @ a
torch.cuda.synchronize()
print("matmul ok", float(b.sum()), flush=True)