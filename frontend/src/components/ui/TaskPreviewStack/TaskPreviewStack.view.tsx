import React from "react";
import { TaskPreviewCardDto } from "../../../models/interfaces/landing.dto";
import styles from "./TaskPreviewStack.module.css";

export interface TaskPreviewStackProps {
  readonly cards: ReadonlyArray<TaskPreviewCardDto>;
  readonly phone?: boolean;
}

export const TaskPreviewStack: React.FC<TaskPreviewStackProps> = ({
  cards,
  phone = false,
}) => {
  const containerClass = [styles.mockPatch, phone ? styles.phone : ""]
    .filter(Boolean)
    .join(" ");

  return (
    <div className={containerClass}>
      {cards.map((card) => {
        const cardClass = [
          styles.mockCard,
          card.variant === "urgent-brick" ? styles.urgent : "",
        ]
          .filter(Boolean)
          .join(" ");

        return (
          <div className={cardClass} key={card.id}>
            <b>{card.title}</b>
            <span>{card.subtitle}</span>
          </div>
        );
      })}
    </div>
  );
};
