
import { useCallback, useState } from "react";
import { useAppDispatch } from "./useAppDispatch";
import { useAppSelector } from "./useAppSelector";
import { RootState } from "../store";
import {
  fetchPrescriptions,
  fetchPrescriptionById,
  createPrescription,
  updatePrescription,
  deletePrescription,
  downloadPrescriptionFile,
  setFilePreview,
  clearCurrentPrescription,
  clearError,
  clearFilePreview,
  setFileInfo,
} from "../store/slices/prescriptionsSlice";
import { Prescription } from "../types";

export const usePrescriptions = () => {
  const dispatch = useAppDispatch();

  const {
    prescriptions,
    currentPrescription,
    loading,
    error,
    filePreview,
    fileInfo,
  } = useAppSelector((state: RootState) => state.prescriptions);

  const [uploadedFile, setUploadedFileState] = useState<File | null>(null);

  const getAllPrescriptions = useCallback(async () => {
    try {
      await dispatch(fetchPrescriptions()).unwrap();
    } catch (err) {
      // Error is handled by the reducer.
    }
  }, [dispatch]);

  const getPrescriptionById = useCallback(
    async (id: number) => {
      try {
        await dispatch(fetchPrescriptionById(id)).unwrap();
      } catch (err) {
        // Error is handled by the reducer.
      }
    },
    [dispatch]
  );

  const createPrescriptionRecord = useCallback(
    async (
      prescriptionData: Omit<Prescription, "id" | "createdAt" | "updatedAt">,
      file?: File
    ) => {
      try {
        const result = await dispatch(
          createPrescription({ prescriptionData, file })
        ).unwrap();

        if (result) {
          dispatch(clearFilePreview());
          setUploadedFileState(null);
        }

        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const updatePrescriptionRecord = useCallback(
    async (
      id: number,
      prescriptionData: Partial<Prescription>,
      file?: File
    ) => {
      try {
        const result = await dispatch(
          updatePrescription({ id, prescriptionData, file })
        ).unwrap();

        if (result) {
          dispatch(clearFilePreview());
          setUploadedFileState(null);
        }

        return true;
      } catch (err) {
        return false;
      }
    },
    [dispatch]
  );

  const deletePrescriptionRecord = useCallback(
    async (id: number) => {
      try {
        await dispatch(deletePrescription(id)).unwrap();
      } catch (err) {
        // Error is handled by the reducer.
      }
    },
    [dispatch]
  );

  const clearPrescription = useCallback(() => {
    dispatch(clearCurrentPrescription());
  }, [dispatch]);

  const downloadFile = useCallback(
    async (id: number, fileName: string) => {
      try {
        const blob = await dispatch(downloadPrescriptionFile(id)).unwrap();

        if (!blob) {
          return false;
        }

        const url = window.URL.createObjectURL(blob);
        const link = document.createElement("a");

        link.href = url;
        link.setAttribute(
          "download",
          fileName || `prescription-${id}.pdf`
        );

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

  const clearPreview = useCallback(() => {
    dispatch(clearFilePreview());
    setUploadedFileState(null);
  }, [dispatch]);

  const clearErrorMessage = useCallback(() => {
    dispatch(clearError());
  }, [dispatch]);

  return {
    prescriptions,
    currentPrescription,
    loading,
    error,
    filePreview,
    fileInfo,
    uploadedFile,
    getAllPrescriptions,
    getPrescriptionById,
    createPrescriptionRecord,
    updatePrescriptionRecord,
    deletePrescriptionRecord,
    downloadFile,
    previewFile,
    clearPrescription,
    clearPreview,
    clearErrorMessage,
  };
};
