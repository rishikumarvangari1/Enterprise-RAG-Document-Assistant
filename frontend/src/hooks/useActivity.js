import { useState } from "react";
import { getActivity } from "../api/activityLog";

// Reads the activity log once when the page opens.
function useActivity() {
  const [events] = useState(getActivity);
  return events;
}

export default useActivity;
