import { Loader2 } from "lucide-react";
import "./common.css";

function Loader({ text = "Loading..." }) {
  return (
    <div className="loader" role="status">
      <Loader2 size={30} className="spin" aria-hidden="true" />
      <span>{text}</span>
    </div>
  );
}

export default Loader;
