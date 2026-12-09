
import { createSlice, createAsyncThunk } from "@reduxjs/toolkit";
import type { MedicalRecord, MedicalRecordRequest } from "../../types";
import { medicalRecordsApi } from "../../services/api";

interface MedicalRecordsState {
  records: MedicalRecord[];
  currentRecord: MedicalRecord | null;
  loading: boolean;
  error: string | null;
}

const initialState: MedicalRecordsState = {
  records: [],
  currentRecord: null,
  loading: false,
  error: null,
};

export const fetchMedicalRecords = createAsyncThunk<MedicalRecord[]>(
  "medicalRecords/fetchAll",
  async () => {
    const response = await medicalRecordsApi.getAll();
    return response.data;
  }
);

export const fetchMedicalRecordById = createAsyncThunk<MedicalRecord, number>(
  "medicalRecords/fetchById",
  async (id) => {
    const response = await medicalRecordsApi.getById(id);
    return response.data;
  }
);

export const createMedicalRecord = createAsyncThunk<
  MedicalRecord,
  MedicalRecordRequest
>(
  "medicalRecords/create",
  async (recordData) => {
    const response = await medicalRecordsApi.create(recordData);
    return response.data;
  }
);

export const updateMedicalRecord = createAsyncThunk<
  MedicalRecord,
  { id: number; recordData: Partial<MedicalRecordRequest> }
>(
  "medicalRecords/update",
  async ({ id, recordData }) => {
    const response = await medicalRecordsApi.update(id, recordData);
    return response.data;
  }
);

export const deleteMedicalRecord = createAsyncThunk<number, number>(
  "medicalRecords/delete",
  async (id) => {
    await medicalRecordsApi.delete(id);
    return id;
  }
);

const medicalRecordsSlice = createSlice({
  name: "medicalRecords",
  initialState,
  reducers: {
    clearCurrentRecord: (state) => {
      state.currentRecord = null;
    },
    clearError: (state) => {
      state.error = null;
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(fetchMedicalRecords.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchMedicalRecords.fulfilled, (state, action) => {
        state.loading = false;
        state.records = Array.isArray(action.payload) ? action.payload : [];
      })
      .addCase(fetchMedicalRecords.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to fetch medical records";
      })

      .addCase(fetchMedicalRecordById.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchMedicalRecordById.fulfilled, (state, action) => {
        state.loading = false;
        state.currentRecord = action.payload;
      })
      .addCase(fetchMedicalRecordById.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to fetch medical record";
      })

      .addCase(createMedicalRecord.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(createMedicalRecord.fulfilled, (state, action) => {
        state.loading = false;
        if (action.payload) {
          state.records.push(action.payload);
        }
      })
      .addCase(createMedicalRecord.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to create medical record";
      })

      .addCase(updateMedicalRecord.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(updateMedicalRecord.fulfilled, (state, action) => {
        state.loading = false;

        const index = state.records.findIndex(
          (record) => record.id === action.payload.id
        );

        if (index !== -1) {
          state.records[index] = action.payload;
        }

        if (state.currentRecord?.id === action.payload.id) {
          state.currentRecord = action.payload;
        }
      })
      .addCase(updateMedicalRecord.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to update medical record";
      })

      .addCase(deleteMedicalRecord.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(deleteMedicalRecord.fulfilled, (state, action) => {
        state.loading = false;
        state.records = state.records.filter(
          (record) => record.id !== action.payload
        );

        if (state.currentRecord?.id === action.payload) {
          state.currentRecord = null;
        }
      })
      .addCase(deleteMedicalRecord.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to delete medical record";
      });
  },
});

export const { clearCurrentRecord, clearError } = medicalRecordsSlice.actions;

export default medicalRecordsSlice.reducer;
