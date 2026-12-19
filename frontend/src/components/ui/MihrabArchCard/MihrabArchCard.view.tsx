import React from "react";
import {
  ArchColorVariant,
  PillarArchDto,
} from "../../../models/interfaces/landing.dto";
import styles from "./MihrabArchCard.module.css";

export interface MihrabArchCardProps {
  readonly iconType: PillarArchDto["iconType"];
  readonly title: string;
  readonly description: string;
  readonly colorVariant: ArchColorVariant;
}

const PillarIcon: React.FC<{
  readonly iconType: PillarArchDto["iconType"];
}> = ({ iconType }) => {
  return (
    <span className={styles.icon} aria-hidden="true">
      {iconType === "chat" ? (
        <svg viewBox="0 0 32 32">
          <path d="M5 7.5h14a4 4 0 0 1 4 4v4a4 4 0 0 1-4 4h-7l-5 4v-4H5a4 4 0 0 1-4-4v-4a4 4 0 0 1 4-4Z" />
          <path d="M20 12.5h6a4 4 0 0 1 4 4v3a4 4 0 0 1-4 4h-1v3l-4-3h-4" />
        </svg>
      ) : iconType === "calendar" ? (
        <svg viewBox="0 0 32 32">
          <rect x="4" y="7" width="24" height="21" rx="3" />
          <path d="M10 3v8M22 3v8M4 14h24M10 21l4 4 8-9" />
        </svg>
      ) : (
        <svg viewBox="0 0 32 32">
          <path d="M7 3h17a3 3 0 0 1 3 3v23H10a3 3 0 0 1-3-3zM12 3v26M16 11h7M16 17h7" />
        </svg>
      )}
    </span>
  );
};

export const MihrabArchCard: React.FC<MihrabArchCardProps> = ({
  iconType,
  title,
  description,
  colorVariant,
}) => {
  const variantClass =
    colorVariant === "brick"
      ? styles.brick
      : colorVariant === "teal"
        ? styles.teal
        : styles.navy;

  return (
    <article className={`${styles.card} ${variantClass}`}>
      <PillarIcon iconType={iconType} />
      <h3>{title}</h3>
      <p>{description}</p>
    </article>
  );
};
