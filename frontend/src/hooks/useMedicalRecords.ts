
import { useCallback } from "react";
import { useAppDispatch } from "./useAppDispatch";
import { useAppSelector } from "./useAppSelector";
import type { RootState } from "../store";
import type { MedicalRecordRequest } from "../types";

import {
  fetchMedicalRecords,
  fetchMedicalRecordById,
  createMedicalRecord,
  updateMedicalRecord,
  deleteMedicalRecord,
  clearCurrentRecord,
} from "../store/slices/medicalRecordsSlice";

export const useMedicalRecords = () => {
  const dispatch = useAppDispatch();

  const { records, currentRecord, loading, error } = useAppSelector(
    (state: RootState) => state.medicalRecords
  );

  const getAllRecords = useCallback(async () => {
    try {
      await dispatch(fetchMedicalRecords()).unwrap();
    } catch {
      // Error is stored by the reducer.
    }
  }, [dispatch]);

  const getRecordById = useCallback(
    async (id: number) => {
      try {
        await dispatch(fetchMedicalRecordById(id)).unwrap();
      } catch {
        // Error is stored by the reducer.
      }
    },
    [dispatch]
  );

  const createRecord = useCallback(
    async (recordData: MedicalRecordRequest) => {
      try {
        await dispatch(createMedicalRecord(recordData)).unwrap();
        return true;
      } catch {
        return false;
      }
    },
    [dispatch]
  );

  const updateRecord = useCallback(
    async (
      id: number,
      recordData: Partial<MedicalRecordRequest>
    ) => {
      try {
        await dispatch(updateMedicalRecord({ id, recordData })).unwrap();
        return true;
      } catch {
        return false;
      }
    },
    [dispatch]
  );

  const deleteRecord = useCallback(
    async (id: number) => {
      try {
        await dispatch(deleteMedicalRecord(id)).unwrap();
      } catch {
        // Error is stored by the reducer.
      }
    },
    [dispatch]
  );

  const clearRecord = useCallback(() => {
    dispatch(clearCurrentRecord());
  }, [dispatch]);

  return {
    records,
    currentRecord,
    loading,
    error,
    getAllRecords,
    getRecordById,
    createRecord,
    updateRecord,
    deleteRecord,
    clearRecord,
  };
};
