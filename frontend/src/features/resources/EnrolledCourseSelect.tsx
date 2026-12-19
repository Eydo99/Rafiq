import type { EnrolledCourseDto } from "../../models/interfaces/resources.dto";

interface Props {
  readonly courseId: string;
  readonly courses?: ReadonlyArray<EnrolledCourseDto>;
  readonly loading: boolean;
  readonly onChange: (courseId: string) => void;
}

export function EnrolledCourseSelect({
  courseId,
  courses,
  loading,
  onChange,
}: Props) {
  return (
    <label>
      Course
      <select
        className="themed-select"
        value={courseId}
        disabled={!courses?.length}
        onChange={(event) => onChange(event.target.value)}
      >
        <option value="">
          {loading
            ? "Loading courses…"
            : courses?.length
              ? "All enrolled courses"
              : "No enrolled courses to show"}
        </option>
        {courses?.map(({ id, name }) => (
          <option key={id} value={id}>
            {name}
          </option>
        ))}
      </select>
    </label>
  );
}
