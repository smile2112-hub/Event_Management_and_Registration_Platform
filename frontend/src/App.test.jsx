import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { DynamicField } from "./App.jsx";

describe("DynamicField", () => {
  it("renders a required email input and forwards its value", () => {
    const onChange = vi.fn();

    render(
      <DynamicField
        field={{ id: "email", label: "Email address", type: "email", required: true }}
        value=""
        onChange={onChange}
      />,
    );

    const input = screen.getByLabelText("Email address");
    expect(input.type).toBe("email");
    expect(input.required).toBe(true);
    fireEvent.change(input, { target: { value: "ada@example.test" } });
    expect(onChange).toHaveBeenCalledWith("ada@example.test");
  });

  it("updates radio choices with the selected option", () => {
    const onChange = vi.fn();

    render(
      <DynamicField
        field={{ id: "attendance", label: "Attendance", type: "radio", required: true, options: ["Online", "In person"] }}
        value=""
        onChange={onChange}
      />,
    );

    fireEvent.click(screen.getByLabelText("In person"));
    expect(onChange).toHaveBeenCalledWith("In person");
  });

  it("adds and removes checkbox choices without losing selected values", () => {
    const onChange = vi.fn();
    const field = {
      id: "interests",
      label: "Interests",
      type: "checkbox",
      required: false,
      options: ["Talks", "Workshops"],
    };
    const { rerender } = render(<DynamicField field={field} value={[]} onChange={onChange} />);

    fireEvent.click(screen.getByLabelText("Talks"));
    expect(onChange).toHaveBeenCalledWith(["Talks"]);

    rerender(<DynamicField field={field} value={["Talks", "Workshops"]} onChange={onChange} />);
    fireEvent.click(screen.getByLabelText("Talks"));
    expect(onChange).toHaveBeenLastCalledWith(["Workshops"]);
  });
});
