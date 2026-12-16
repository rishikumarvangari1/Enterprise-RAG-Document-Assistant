import "./common.css";

// title and action are optional.
// action is a place for something like a button in the card header.
function Card({ title, action, children }) {
  return (
    <section className="card">
      {(title || action) && (
        <div className="card__header">
          <h3 className="card__title">{title}</h3>
          {action}
        </div>
      )}
      <div className="card__body">{children}</div>
    </section>
  );
}

export default Card;