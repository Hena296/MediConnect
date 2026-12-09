
import { useCallback, useState } from "react";
import { useAppDispatch } from "./useAppDispatch";
import { useAppSelector } from "./useAppSelector";
import { RootState } from "../store";
import {
  fetchLabReports,
  fetchLabReportsByPatient,
  fetchLabReportsByDoctor,
  fetchLabReportById,
  createLabReport,
  updateLabReport,
  deleteLabReport,
  downloadLabReportFile,
  setFilePreview,
  clearCurrentReport,
  clearFilePreview,
  setFileInfo,
  clearError,
} from "../store/slices/labReportsSlice";
import { LabReport } from "../types";

export const useLabReports = () => {
  const dispatch = useAppDispatch();

  const { reports, currentReport, loading, error, filePreview, fileInfo } =
    useAppSelector((state: RootState) => state.labReports);

  const [uploadedFile, setUploadedFileState] = useState<File | null>(null);

  const getAllReports = useCallback(async () => {
    try {
      await dispatch(fetchLabReports()).unwrap();
    } catch (err) {
      // Error is handled by the reducer.
    }
  }, [dispatch]);

  const getReportsByPatient = useCallback(
    async (patientId: number) => {
      try {
        await dispatch(fetchLabReportsByPatient(patientId)).unwrap();
      } catch (err) {
        // Error is handled by the reducer.
      }
    },
    [dispatch]
  );

  const getReportsByDoctor = useCallback(
    async (doctorId: number) => {
      try {
        await dispatch(fetchLabReportsByDoctor(doctorId)).unwrap();
      } catch (err) {
        // Error is handled by the reducer.
      }
    },
    [dispatch]
  );

  const getReportById = useCallback(
    async (id: number) => {
      try {
        await dispatch(fetchLabReportById(id)).unwrap();
      } catch (err) {
        // Error is handled by the reducer.
      }
    },
    [dispatch]
  );

  const createReport = useCallback(
    async (
      reportData: Omit<LabReport, "id" | "createdAt" | "updatedAt">,
      file?: File
    ) => {
      try {
        await dispatch(createLabReport({ reportData, file })).unwrap();
        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const updateReport = useCallback(
    async (id: number, reportData: Partial<LabReport>, file?: File) => {
      try {
        await dispatch(updateLabReport({ id, reportData, file })).unwrap();
        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const deleteReport = useCallback(
    async (id: number) => {
      try {
        await dispatch(deleteLabReport(id)).unwrap();
        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const downloadFile = useCallback(
    async (id: number, fileName: string) => {
      try {
        const blob = await dispatch(downloadLabReportFile(id)).unwrap();

        if (!blob) {
          return false;
        }

        const url = window.URL.createObjectURL(blob);
        const link = document.createElement("a");

        link.href = url;
        link.setAttribute("download", fileName || `lab-report-${id}.pdf`);

        document.body.appendChild(link);
        link.click();
        link.parentNode?.removeChild(link);

        window.URL.revokeObjectURL(url);

        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const previewFile = useCallback(
    async (file: File) => {
      try {
        await dispatch(setFilePreview(file)).unwrap();

        const fileInfo = {
          name: file.name,
          size: file.size,
          type: file.type,
          lastModified: file.lastModified,
        };

        dispatch(setFileInfo(fileInfo));
        setUploadedFileState(file);

        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const clearReport = useCallback(() => {
    dispatch(clearCurrentReport());
  }, [dispatch]);

  const clearPreview = useCallback(() => {
    dispatch(clearFilePreview());
    setUploadedFileState(null);
  }, [dispatch]);

  const clearErrorMessage = useCallback(() => {
    dispatch(clearError());
  }, [dispatch]);

  return {
    reports,
    currentReport,
    loading,
    error,
    filePreview,
    fileInfo,
    uploadedFile,
    getAllReports,
    getReportsByPatient,
    getReportsByDoctor,
    getReportById,
    createReport,
    updateReport,
    deleteReport,
    downloadFile,
    previewFile,
    clearReport,
    clearPreview,
    clearErrorMessage,
  };
};
