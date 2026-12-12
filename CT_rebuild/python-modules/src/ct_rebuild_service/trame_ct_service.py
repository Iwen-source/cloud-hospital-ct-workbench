from __future__ import annotations

import argparse
import os
import threading
import time
from pathlib import Path

import numpy as np
import SimpleITK as sitk
import vtk
from trame.app import get_server
from trame.ui.vuetify3 import SinglePageLayout
from trame.widgets import vtk as vtk_widgets
from trame.widgets import vuetify3 as v3


def build_volume_property(preset: str) -> vtk.vtkVolumeProperty:
    color = vtk.vtkColorTransferFunction()
    opacity = vtk.vtkPiecewiseFunction()
    grad_opacity = vtk.vtkPiecewiseFunction()

    if preset == "bone":
        color.AddRGBPoint(-1000, 0.0, 0.0, 0.0)
        color.AddRGBPoint(-200, 0.25, 0.22, 0.22)
        color.AddRGBPoint(150, 0.75, 0.70, 0.68)
        color.AddRGBPoint(500, 0.95, 0.92, 0.90)
        color.AddRGBPoint(1500, 1.0, 1.0, 1.0)
        opacity.AddPoint(-1000, 0.00)
        opacity.AddPoint(-350, 0.00)
        opacity.AddPoint(-120, 0.01)
        opacity.AddPoint(120, 0.08)
        opacity.AddPoint(300, 0.20)
        opacity.AddPoint(700, 0.45)
        opacity.AddPoint(1600, 0.65)
    else:
        color.AddRGBPoint(-1000, 0.0, 0.0, 0.0)
        color.AddRGBPoint(-300, 0.20, 0.16, 0.16)
        color.AddRGBPoint(40, 0.65, 0.58, 0.56)
        color.AddRGBPoint(220, 0.88, 0.82, 0.80)
        color.AddRGBPoint(900, 1.0, 1.0, 1.0)
        opacity.AddPoint(-1000, 0.00)
        opacity.AddPoint(-450, 0.00)
        opacity.AddPoint(-120, 0.02)
        opacity.AddPoint(80, 0.12)
        opacity.AddPoint(260, 0.20)
        opacity.AddPoint(900, 0.32)

    grad_opacity.AddPoint(0, 0.00)
    grad_opacity.AddPoint(30, 0.05)
    grad_opacity.AddPoint(90, 0.20)
    grad_opacity.AddPoint(220, 0.60)

    prop = vtk.vtkVolumeProperty()
    prop.SetColor(color)
    prop.SetScalarOpacity(opacity)
    prop.SetGradientOpacity(grad_opacity)
    prop.ShadeOn()
    prop.SetInterpolationTypeToLinear()
    prop.SetAmbient(0.15)
    prop.SetDiffuse(0.9)
    prop.SetSpecular(0.25)
    prop.SetSpecularPower(12.0)
    return prop


def read_dicom_series(path: Path) -> sitk.Image:
    reader = sitk.ImageSeriesReader()
    files = reader.GetGDCMSeriesFileNames(str(path))
    if not files:
        raise FileNotFoundError(f"No readable DICOM series found: {path}")
    reader.SetFileNames(files)
    return reader.Execute()


def load_vtk_image(path: Path) -> vtk.vtkImageData:
    if path.is_dir():
        sitk_img = read_dicom_series(path)
    elif path.suffix.lower() in {".nrrd", ".nhdr"}:
        reader = vtk.vtkNrrdReader()
        reader.SetFileName(str(path))
        reader.Update()
        return reader.GetOutput()
    else:
        sitk_img = sitk.ReadImage(str(path))

    arr = sitk.GetArrayFromImage(sitk_img).astype(np.float32)
    z, y, x = arr.shape
    importer = vtk.vtkImageImport()
    data = arr.tobytes(order="C")
    importer.CopyImportVoidPointer(data, len(data))
    importer.SetDataScalarTypeToFloat()
    importer.SetNumberOfScalarComponents(1)
    importer.SetDataExtent(0, x - 1, 0, y - 1, 0, z - 1)
    importer.SetWholeExtent(0, x - 1, 0, y - 1, 0, z - 1)
    sx, sy, sz = sitk_img.GetSpacing()
    importer.SetDataSpacing(sx, sy, sz)
    importer.Update()
    return importer.GetOutput()


def main() -> None:
    parser = argparse.ArgumentParser(description="Trame VTK CT viewer service")
    parser.add_argument("--input", required=True, help="CT input path")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=9590)
    parser.add_argument("--backend", default="aiohttp", choices=["aiohttp", "tornado"])
    parser.add_argument(
        "--idle-timeout",
        type=int,
        default=0,
        help="Exit automatically after this many seconds. 0 disables timeout.",
    )
    args = parser.parse_args()

    vtk_img = load_vtk_image(Path(args.input))
    mapper = vtk.vtkSmartVolumeMapper()
    mapper.SetInputData(vtk_img)
    mapper.SetBlendModeToComposite()

    volume = vtk.vtkVolume()
    volume.SetMapper(mapper)
    volume.SetProperty(build_volume_property("bone"))

    renderer = vtk.vtkRenderer()
    renderer.SetBackground(0.06, 0.06, 0.07)
    renderer.AddVolume(volume)
    render_window = vtk.vtkRenderWindow()
    render_window.AddRenderer(renderer)
    render_window.SetOffScreenRendering(1)
    interactor = vtk.vtkRenderWindowInteractor()
    interactor.SetRenderWindow(render_window)
    renderer.ResetCamera()

    server = get_server(client_type="vue3")
    state, ctrl = server.state, server.controller
    state.trame__title = "CT 3D VTK Viewer"
    state.preset = "bone"
    view_ref = {}

    def update_view(push_camera: bool = False) -> None:
        if "view" in view_ref:
            view_ref["view"].update(push_camera=push_camera)

    def reset_camera() -> None:
        if "view" in view_ref:
            view_ref["view"].reset_camera()

    @state.change("preset")
    def on_preset(preset, **_):
        volume.SetProperty(build_volume_property(preset))
        update_view(push_camera=True)

    with SinglePageLayout(server) as layout:
        layout.title.set_text("CT 3D VTK Viewer")
        with layout.toolbar:
            v3.VSelect(label="Preset", v_model=("preset", "bone"), items=(["bone", "soft"],), density="compact", hide_details=True)
            v3.VBtn("Reset Camera", click=ctrl.view_reset_camera, density="compact", variant="tonal")
        with layout.content:
            view = vtk_widgets.VtkRemoteView(render_window, interactive_ratio=1, interactive_quality=90)
            view_ref["view"] = view
            ctrl.view_update = update_view
            ctrl.view_reset_camera = reset_camera

    print(f"Trame CT viewer: http://{args.host}:{args.port}/index.html", flush=True)
    if args.idle_timeout > 0:
        def exit_after_timeout() -> None:
            time.sleep(args.idle_timeout)
            print(f"Trame CT viewer idle timeout reached: {args.idle_timeout}s", flush=True)
            os._exit(0)

        threading.Thread(target=exit_after_timeout, daemon=True).start()

    try:
        server.start(exec_mode="main", backend=args.backend, host=args.host, port=args.port, open_browser=False)
    except KeyboardInterrupt:
        print("Trame CT viewer stopped.", flush=True)


if __name__ == "__main__":
    main()
