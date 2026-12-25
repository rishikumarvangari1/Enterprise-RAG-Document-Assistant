import { useNavigate } from "react-router-dom";
import Dropzone from "../documents/Dropzone";
import useUploads from "../../hooks/useUploads";
import { ROUTES } from "../../utils/constants";

// Starts uploading right away, then opens the Upload page to show progress.
function QuickUpload() {
  const { addFiles } = useUploads();
  const navigate = useNavigate();

  const handleFiles = (files) => {
    addFiles(files, { autoStart: true });
    navigate(ROUTES.UPLOAD);
  };

  return <Dropzone compact onFiles={handleFiles} />;
}

export default QuickUpload;
