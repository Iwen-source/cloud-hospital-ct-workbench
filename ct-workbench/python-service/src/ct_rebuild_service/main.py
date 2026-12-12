from __future__ import annotations

from io import BytesIO
import os
import json
import gc
import logging
from pathlib import Path
import socket
import subprocess
import sys
import threading
import time
import traceback
from contextlib import contextmanager

from fastapi import FastAPI, HTTPException, Query, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import HTMLResponse, StreamingResponse
from pydantic import BaseModel

from . import imaging
from .paths import data_root, default_output_root, safe_output_root, safe_resolve_path, safe_slug, stable_path_hash


app = FastAPI(title="CT Rebuild Python Imaging API", version="0.1.0")

logging.basicConfig(
    level=os.getenv("CT_REBUILD_LOG_LEVEL", "INFO"),
    format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
)
logger = logging.getLogger("ct_rebuild_service")

VOLUME_SEMAPHORE = threading.BoundedSemaphore(int(os.getenv("CT_REBUILD_VOLUME_CONCURRENCY", "2")))
SLICE_SEMAPHORE = threading.BoundedSemaphore(int(os.getenv("CT_REBUILD_SLICE_CONCURRENCY", "3")))
HISTOGRAM_SEMAPHORE = threading.BoundedSemaphore(int(os.getenv("CT_REBUILD_HISTOGRAM_CONCURRENCY", "2")))
RENDER_SEMAPHORE = threading.BoundedSemaphore(int(os.getenv("CT_REBUILD_RENDER_CONCURRENCY", "1")))
TASK_WAIT_SECONDS = float(os.getenv("CT_REBUILD_TASK_WAIT_SECONDS", "2.0"))
SLICE_TASK_WAIT_SECONDS = float(os.getenv("CT_REBUILD_SLICE_TASK_WAIT_SECONDS", "8.0"))


def memory_mb() -> float | None:
    try:
        import resource

        usage = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss
        return round(float(usage) / 1024.0, 1)
    except Exception:
        return None


@contextmanager
def guarded_task(kind: str, input_path: str | None, semaphore: threading.BoundedSemaphore, status_code: int = 503, wait_seconds: float | None = None):
    started = time.monotonic()
    acquired = semaphore.acquire(timeout=TASK_WAIT_SECONDS if wait_seconds is None else wait_seconds)
    if not acquired:
        logger.warning("busy kind=%s input=%s", kind, input_path or "-")
        raise HTTPException(
            status_code=status_code,
            detail={
                "code": "SERVICE_BUSY",
                "kind": kind,
                "message": f"{kind} is busy, please retry shortly",
            },
            headers={"Retry-After": "1"},
        )
    try:
        logger.info("start kind=%s input=%s memMB=%s", kind, input_path or "-", memory_mb())
        yield
        elapsed_ms = int((time.monotonic() - started) * 1000)
        logger.info("done kind=%s input=%s elapsedMs=%s memMB=%s", kind, input_path or "-", elapsed_ms, memory_mb())
    except HTTPException:
        raise
    except imaging.OriginalCtNotFoundError as exc:
        raise original_ct_http_exception(exc) from exc
    except Exception as exc:
        elapsed_ms = int((time.monotonic() - started) * 1000)
        logger.error(
            "failed kind=%s input=%s elapsedMs=%s error=%s\n%s",
            kind,
            input_path or "-",
            elapsed_ms,
            exc,
            traceback.format_exc(),
        )
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    finally:
        semaphore.release()
        if kind.startswith("render") or kind in {"segment", "metal", "montage"}:
            gc.collect()


@app.middleware("http")
async def request_logger(request: Request, call_next):
    started = time.monotonic()
    try:
        response = await call_next(request)
        elapsed_ms = int((time.monotonic() - started) * 1000)
        if request.url.path != "/api/health":
            logger.info("request method=%s path=%s status=%s elapsedMs=%s", request.method, request.url.path, response.status_code, elapsed_ms)
        return response
    except Exception:
        elapsed_ms = int((time.monotonic() - started) * 1000)
        logger.error("unhandled request path=%s elapsedMs=%s\n%s", request.url.path, elapsed_ms, traceback.format_exc())
        raise

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://127.0.0.1:3000",
        "http://localhost:3000",
        "http://127.0.0.1:5173",
        "http://localhost:5173",
        "http://127.0.0.1:8088",
        "http://localhost:8088",
        "http://127.0.0.1:8080",
        "http://localhost:8080",
    ],
    allow_methods=["*"],
    allow_headers=["*"],
)


class SegmentRequest(BaseModel):
    inputPath: str
    outputDir: str | None = None
    caseId: str | None = None
    sequence: str | None = None
    low: float = 200
    high: float = 2800
    openingRadius: int = 1
    closingRadius: int = 2
    minSize: int = 500


class MetalRequest(BaseModel):
    inputPath: str
    outputDir: str | None = None
    caseId: str | None = None
    sequence: str | None = None
    huLow: int = 600
    huHigh: int = 3500
    gradientThreshold: float = 80.0
    openingRadius: int = 1
    closingRadius: int = 2
    minSize: int = 30


class MontageRequest(BaseModel):
    inputPath: str
    outputDir: str | None = None
    caseId: str | None = None
    sequence: str | None = None
    ww: float = 350
    wl: float = 50


class TrameStartRequest(BaseModel):
    inputPath: str
    caseId: str | None = None
    sequence: str | None = None
    host: str = "127.0.0.1"
    port: int = 9590
    forceRestart: bool = False


class TrameStopRequest(BaseModel):
    port: int = 9590


TRAME_PROCESSES: dict[int, subprocess.Popen] = {}
TRAME_INPUTS: dict[int, str] = {}


def png_response(content: bytes) -> StreamingResponse:
    return StreamingResponse(BytesIO(content), media_type="image/png", headers={"Cache-Control": "no-store"})


def original_ct_http_exception(exc: imaging.OriginalCtNotFoundError) -> HTTPException:
    return HTTPException(
        status_code=422,
        detail={
            "code": exc.code,
            "message": str(exc),
            "requestedPath": str(exc.requested_path),
            "requestedRole": exc.requested_role,
        },
    )


def output_dir(value: str | None, input_path: str, case_id: str | None, sequence: str | None, kind: str, params: dict | None = None) -> Path:
    resolved_input = safe_resolve_path(input_path)
    case_slug = safe_slug(case_id, stable_path_hash(resolved_input.parent, resolved_input))
    sequence_slug = safe_slug(sequence or resolved_input.name, "sequence")
    params_hash = stable_path_hash(resolved_input, kind, json.dumps(params or {}, sort_keys=True, ensure_ascii=False))
    return safe_output_root(value) / case_slug / sequence_slug / kind / params_hash


def is_port_open(host: str, port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.settimeout(0.25)
        return sock.connect_ex((host, int(port))) == 0


def trame_url(host: str, port: int) -> str:
    return f"http://{host}:{int(port)}/index.html"


def stop_trame_process(port: int) -> bool:
    proc = TRAME_PROCESSES.pop(int(port), None)
    TRAME_INPUTS.pop(int(port), None)
    if proc is None:
        return False
    if proc.poll() is not None:
        return True
    proc.terminate()
    try:
        proc.wait(timeout=5)
    except subprocess.TimeoutExpired:
        proc.kill()
        proc.wait(timeout=5)
    return True


@app.get("/api/health")
def health() -> dict:
    return {"status": "UP", "dataRootConfigured": data_root().exists()}


@app.get("/api/trame/status")
def trame_status(host: str = Query("127.0.0.1"), port: int = Query(9590)) -> dict:
    return {
        "running": is_port_open(host, port),
        "url": trame_url(host, port),
        "host": host,
        "port": int(port),
        "inputPathHash": stable_path_hash(TRAME_INPUTS.get(int(port), "")) if TRAME_INPUTS.get(int(port)) else "",
    }


@app.post("/api/trame/start")
def trame_start(payload: TrameStartRequest) -> dict:
    try:
        resolved_input = safe_resolve_path(payload.inputPath)
        current_input = TRAME_INPUTS.get(int(payload.port))
        if current_input and current_input != str(resolved_input):
            payload.forceRestart = True
        if payload.forceRestart and payload.port in TRAME_PROCESSES:
            stop_trame_process(payload.port)

        if not payload.forceRestart and is_port_open(payload.host, payload.port):
            return {"running": True, "url": trame_url(payload.host, payload.port), "reused": True, "inputPathHash": stable_path_hash(str(resolved_input))}

        log_dir = default_output_root() / "logs"
        log_dir.mkdir(parents=True, exist_ok=True)
        log_path = log_dir / f"trame_{payload.port}.log"
        log_file = log_path.open("a", encoding="utf-8")
        cmd = [
            sys.executable,
            "-m",
            "ct_rebuild_service.trame_ct_service",
            "--input",
            str(resolved_input),
            "--host",
            payload.host,
            "--port",
            str(payload.port),
            "--backend",
            "aiohttp",
        ]
        env = dict(os.environ)
        src_dir = Path(__file__).resolve().parents[1]
        env["PYTHONPATH"] = str(src_dir) + (":" + env["PYTHONPATH"] if env.get("PYTHONPATH") else "")
        proc = subprocess.Popen(cmd, stdout=log_file, stderr=subprocess.STDOUT, env=env)
        TRAME_PROCESSES[payload.port] = proc
        TRAME_INPUTS[payload.port] = str(resolved_input)

        for _ in range(80):
            if is_port_open(payload.host, payload.port):
                return {
                    "running": True,
                    "url": trame_url(payload.host, payload.port),
                    "reused": False,
                    "logPath": str(log_path),
                    "inputPathHash": stable_path_hash(str(resolved_input)),
                }
            if proc.poll() is not None:
                break
            time.sleep(0.25)

        raise RuntimeError(f"Trame service failed to start, see log: {log_path}")
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


@app.post("/api/trame/stop")
def trame_stop(payload: TrameStopRequest) -> dict:
    stopped = stop_trame_process(payload.port)
    return {"stopped": stopped, "port": int(payload.port)}


@app.post("/api/trame/stop-beacon")
def trame_stop_beacon(port: int = Query(9590)) -> dict:
    stopped = stop_trame_process(port)
    return {"stopped": stopped, "port": int(port)}


@app.get("/api/volume/info")
def volume_info(inputPath: str = Query(...), caseId: str | None = Query(None), seriesId: str | None = Query(None)) -> dict:
    input_path = str(safe_resolve_path(inputPath))
    with guarded_task("volume-info", input_path, VOLUME_SEMAPHORE):
        logger.info("[IMAGE_REQUEST] caseId: %s", caseId or "-")
        logger.info("[IMAGE_REQUEST] seriesId: %s", seriesId or "-")
        return imaging.image_info(input_path)


@app.get("/api/volume/slice.png")
def volume_slice(
    inputPath: str = Query(...),
    plane: str = Query("axial"),
    index: int = Query(0),
    ww: float = Query(80.0),
    wl: float = Query(40.0),
    filterMode: str = Query("none"),
    variance: float = Query(0.3),
    resultMode: str = Query("normal"),
    edgeMethod: str = Query("sobel"),
    edgeThreshold: float = Query(80.0),
    thresholdLow: float | None = Query(None),
    thresholdHigh: float | None = Query(None),
    overlayMaskPath: str | None = Query(None),
    autoWindow: bool = Query(False),
    autoCrop: bool = Query(False),
    caseId: str | None = Query(None),
    seriesId: str | None = Query(None),
) -> StreamingResponse:
    input_path = str(safe_resolve_path(inputPath))
    normalized_overlay = str(safe_resolve_path(overlayMaskPath)) if overlayMaskPath else None
    slice_key = imaging.normalized_slice_key(
        input_path,
        plane,
        index,
        ww,
        wl,
        filterMode,
        variance,
        resultMode,
        edgeMethod,
        edgeThreshold,
        thresholdLow,
        thresholdHigh,
        normalized_overlay,
        autoWindow,
        autoCrop,
    )
    with imaging.slice_render_lock(slice_key):
        with guarded_task("slice", input_path, SLICE_SEMAPHORE, status_code=429, wait_seconds=SLICE_TASK_WAIT_SECONDS):
            logger.info("[IMAGE_REQUEST] caseId: %s", caseId or "-")
            logger.info("[IMAGE_REQUEST] seriesId: %s", seriesId or "-")
            logger.info("[IMAGE_REQUEST] requestedPath: %s", input_path)
            content = imaging.cached_slice_png_by_key(slice_key)
    return png_response(content)


@app.get("/api/volume/histogram.png")
def histogram(
    inputPath: str = Query(...),
    plane: str = Query("axial"),
    index: int = Query(0),
    filterMode: str = Query("none"),
    variance: float = Query(0.3),
    caseId: str | None = Query(None),
    seriesId: str | None = Query(None),
) -> StreamingResponse:
    input_path = str(safe_resolve_path(inputPath))
    with guarded_task("histogram", input_path, HISTOGRAM_SEMAPHORE, status_code=429):
        logger.info("[IMAGE_REQUEST] caseId: %s", caseId or "-")
        logger.info("[IMAGE_REQUEST] seriesId: %s", seriesId or "-")
        logger.info("[IMAGE_REQUEST] requestedPath: %s", input_path)
        return png_response(imaging.histogram_png(input_path, plane, index, filterMode, variance))


@app.get("/api/render/static-3d.png")
def static_3d(
    inputPath: str = Query(...),
    maskPath: str | None = Query(None),
    boneIso: float = Query(450),
    softIso: float = Query(80),
    softOpacity: float = Query(0.22),
    renderMode: str = Query("auto"),
    quality: str = Query("standard"),
    background: str = Query("#0a0e14"),
    caseId: str | None = Query(None),
    seriesId: str | None = Query(None),
) -> StreamingResponse:
    input_path = str(safe_resolve_path(inputPath))
    with guarded_task("render-static-3d", input_path, RENDER_SEMAPHORE, status_code=429):
        logger.info("[IMAGE_REQUEST] caseId: %s", caseId or "-")
        logger.info("[IMAGE_REQUEST] seriesId: %s", seriesId or "-")
        logger.info("[IMAGE_REQUEST] requestedPath: %s", input_path)
        return png_response(
            imaging.static_3d_png(
                input_path,
                str(safe_resolve_path(maskPath)) if maskPath else None,
                boneIso,
                softIso,
                softOpacity,
                background,
                renderMode,
                quality,
            )
        )


@app.get("/api/render/plotly-3d.html", response_class=HTMLResponse)
def plotly_3d(
    inputPath: str = Query(...),
    maskPath: str | None = Query(None),
    boneIso: float = Query(450),
    softIso: float = Query(80),
    softOpacity: float = Query(0.22),
    renderMode: str = Query("auto"),
    quality: str = Query("standard"),
    background: str = Query("#0a0e14"),
    zIndex: int | None = Query(None),
    yIndex: int | None = Query(None),
    xIndex: int | None = Query(None),
    caseId: str | None = Query(None),
    seriesId: str | None = Query(None),
) -> HTMLResponse:
    input_path = str(safe_resolve_path(inputPath))
    try:
        with guarded_task("render-plotly-3d", input_path, RENDER_SEMAPHORE, status_code=429):
            logger.info("[IMAGE_REQUEST] caseId: %s", caseId or "-")
            logger.info("[IMAGE_REQUEST] seriesId: %s", seriesId or "-")
            logger.info("[IMAGE_REQUEST] requestedPath: %s", input_path)
            html = imaging.plotly_3d_html(
                    input_path,
                    str(safe_resolve_path(maskPath)) if maskPath else None,
                    boneIso,
                    softIso,
                    softOpacity,
                    background,
                    zIndex,
                    yIndex,
                    xIndex,
                    renderMode,
                    quality,
                )
        return HTMLResponse(
            html
        )
    except HTTPException:
        raise
    except Exception as exc:
        error = str(exc)
        html = (
            "<!doctype html><html><head><meta charset='utf-8'>"
            "<style>html,body{margin:0;background:#0a0e14;color:#e6edf3;font-family:Arial,sans-serif;}"
            ".box{padding:24px;line-height:1.6;}</style></head><body>"
            f"<div class='box'><h3>3D rendering failed</h3><pre>{error}</pre></div>"
            "</body></html>"
        )
        return HTMLResponse(html, status_code=500)


@app.post("/api/segment/threshold")
def segment_threshold(payload: SegmentRequest) -> dict:
    try:
        input_path = str(safe_resolve_path(payload.inputPath))
        _img, volume = imaging.load_ct_cached(input_path)
        mask = imaging.build_3d_mask(volume, payload.low, payload.high, payload.openingRadius, payload.closingRadius, payload.minSize)
        params = payload.dict(exclude={"inputPath", "outputDir"})
        out = output_dir(payload.outputDir, input_path, payload.caseId, payload.sequence, "segmentation", params) / "segmentation_mask.nii.gz"
        imaging.write_mask_like(mask, input_path, out)
        return {"maskPath": str(out), "voxels": int(mask.sum())}
    except imaging.OriginalCtNotFoundError as exc:
        raise original_ct_http_exception(exc) from exc
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


@app.post("/api/artifact/metal")
def metal_artifact(payload: MetalRequest) -> dict:
    try:
        input_path = str(safe_resolve_path(payload.inputPath))
        _img, volume = imaging.load_ct_cached(input_path)
        mask = imaging.build_metal_artifact_mask(
            volume,
            payload.huLow,
            payload.huHigh,
            payload.gradientThreshold,
            payload.openingRadius,
            payload.closingRadius,
            payload.minSize,
        )
        params = payload.dict(exclude={"inputPath", "outputDir"})
        out = output_dir(payload.outputDir, input_path, payload.caseId, payload.sequence, "metal", params) / "metal_artifact_mask.nii.gz"
        imaging.write_mask_like(mask, input_path, out)
        per_slice = mask.sum(axis=(1, 2))
        top = [
            {"index": int(i), "voxels": int(per_slice[i])}
            for i in per_slice.argsort()[-5:][::-1]
            if int(per_slice[i]) > 0
        ]
        return {"maskPath": str(out), "voxels": int(mask.sum()), "topSlices": top}
    except imaging.OriginalCtNotFoundError as exc:
        raise original_ct_http_exception(exc) from exc
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


@app.post("/api/export/montage")
def export_montage(payload: MontageRequest) -> dict:
    try:
        input_path = str(safe_resolve_path(payload.inputPath))
        params = payload.dict(exclude={"inputPath", "outputDir"})
        out = output_dir(payload.outputDir, input_path, payload.caseId, payload.sequence, "reports", params) / "ct_axial_report.png"
        imaging.save_montage(input_path, out, payload.ww, payload.wl)
        return {"path": str(out)}
    except imaging.OriginalCtNotFoundError as exc:
        raise original_ct_http_exception(exc) from exc
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
