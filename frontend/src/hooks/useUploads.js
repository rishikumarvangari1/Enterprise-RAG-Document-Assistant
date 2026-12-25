import { useContext } from "react";
import { UploadContext } from "../context/uploadContext";

// Returns the upload queue and its actions:
// { items, busy, completedUploads, readyCount, finishedCount, addFiles, startAll, retry, remove, clearFinished }
function useUploads() {
  return useContext(UploadContext);
}

export default useUploads;
