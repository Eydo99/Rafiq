import "@testing-library/jest-dom";
import { render, screen } from "@testing-library/react";
import { AppConfigProvider } from "../../../controllers/AppConfigContext";
import { RoomRow } from "../components/RoomRow.view";

function renderRow(props: Partial<React.ComponentProps<typeof RoomRow>> = {}) {
  return render(
    <AppConfigProvider>
      <RoomRow
        id="r-1"
        name="Databases"
        roomType="SUBJECT"
        unreadCount={0}
        isMuted={false}
        isLocked={false}
        isSelected={false}
        onSelect={jest.fn()}
        {...props}
      />
    </AppConfigProvider>,
  );
}

describe("RoomRow", () => {
  it("shows unread count and caps at 99+", () => {
    const { rerender } = renderRow({ unreadCount: 5 });
    expect(screen.getByText("5")).toBeInTheDocument();

    rerender(
      <AppConfigProvider>
        <RoomRow
          id="r-1"
          name="Databases"
          roomType="SUBJECT"
          unreadCount={150}
          isMuted={false}
          isLocked={false}
          isSelected={false}
          onSelect={jest.fn()}
        />
      </AppConfigProvider>,
    );
    expect(screen.getByText("99+")).toBeInTheDocument();
  });

  it("renders muted badge with screen-reader label, locked icon, and selected state", () => {
    renderRow({
      unreadCount: 12,
      isMuted: true,
      isLocked: true,
      isSelected: true,
    });

    expect(screen.getByText("muted")).toBeInTheDocument();
    expect(screen.getByText("12")).toBeInTheDocument();
    expect(screen.getByLabelText("locked")).toBeInTheDocument();
    expect(screen.getByRole("button")).toHaveAttribute("aria-current", "true");
  });
});
