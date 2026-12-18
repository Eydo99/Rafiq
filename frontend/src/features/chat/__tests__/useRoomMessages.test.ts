import { act, renderHook, waitFor } from "@testing-library/react";
import { useRoomMessages } from "../hooks/useRoomMessages";
import type { ChatApiClient } from "../services/chatApi";
import type { ChatUser } from "../services/chatAuth";
import type { ChatMessage, MessagePageResponse } from "../types/chat.types";

const USER: ChatUser = {
  userId: "user-1",
  username: "youssef",
  roleCodes: ["STUDENT"],
};

function makeMsg(overrides: Partial<ChatMessage> = {}): ChatMessage {
  return {
    id: overrides.id ?? "msg-1",
    roomId: overrides.roomId ?? "room-1",
    senderId: overrides.senderId ?? "user-2",
    body: overrides.body ?? "Hello",
    kind: overrides.kind ?? "TEXT",
    status: overrides.status ?? "VISIBLE",
    createdAt: overrides.createdAt ?? "2026-11-20T18:00:00Z",
    ...overrides,
  };
}

function makeMockApi(overrides: Partial<ChatApiClient> = {}): ChatApiClient {
  return {
    getRooms: jest.fn().mockResolvedValue([]),
    getPinned: jest.fn().mockResolvedValue([]),
    sendDeadlineAnnouncement: jest.fn(),
    pinMessage: jest.fn().mockResolvedValue(undefined),
    unpinMessage: jest.fn().mockResolvedValue(undefined),
    getHistory: jest.fn().mockResolvedValue({
      messages: [makeMsg({ id: "m-1", body: "First" })],
      nextCursor: null,
      hasMore: false,
    } as MessagePageResponse),
    getMessagesAfter: jest.fn().mockResolvedValue({
      messages: [],
      nextCursor: null,
      hasMore: false,
    } as MessagePageResponse),
    deleteMessage: jest.fn().mockResolvedValue(undefined),
    restoreMessage: jest.fn().mockResolvedValue(undefined),
    muteUser: jest.fn().mockResolvedValue({
      userId: "user-2",
      expiresAt: null,
      reason: null,
    }),
    unmuteUser: jest.fn().mockResolvedValue(undefined),
    markRoomRead: jest.fn().mockResolvedValue(undefined),
    ...overrides,
  };
}

describe("useRoomMessages", () => {
  it("deduplicates incoming messages by id", async () => {
    const api = makeMockApi();
    const sendViaSocket = jest.fn().mockReturnValue(true);

    const { result } = renderHook(() =>
      useRoomMessages({
        roomId: "room-1",
        user: USER,
        connectionState: "connected",
        sendViaSocket,
        api,
      }),
    );

    await waitFor(() => expect(result.current.messages).toHaveLength(1));

    act(() => {
      result.current.handleRoomEvent({
        eventType: "MESSAGE_CREATED",
        roomId: "room-1",
        timestamp: "2026-11-20T18:01:00Z",
        payload: makeMsg({ id: "m-1", body: "First" }),
      });
    });

    expect(result.current.messages).toHaveLength(1);
  });

  it("replaces optimistic message with server message matching clientMessageId", async () => {
    const api = makeMockApi();
    const sendViaSocket = jest.fn().mockReturnValue(true);

    const { result } = renderHook(() =>
      useRoomMessages({
        roomId: "room-1",
        user: USER,
        connectionState: "connected",
        sendViaSocket,
        api,
      }),
    );

    await waitFor(() => expect(result.current.messages).toHaveLength(1));

    act(() => {
      result.current.sendMessage("Optimistic hello");
    });

    expect(result.current.messages).toHaveLength(2);
    const optimistic = result.current.messages[1];
    expect(optimistic.localState).toBe("sending");
    expect(optimistic.clientMessageId).toBeDefined();

    act(() => {
      result.current.handleRoomEvent({
        eventType: "MESSAGE_CREATED",
        roomId: "room-1",
        timestamp: "2026-11-20T18:02:00Z",
        payload: {
          ...makeMsg({
            id: "server-99",
            senderId: USER.userId,
            body: "Optimistic hello",
          }),
          clientMessageId: optimistic.clientMessageId,
        },
      });
    });

    expect(result.current.messages).toHaveLength(2);
    expect(result.current.messages[1].id).toBe("server-99");
    expect(result.current.messages[1].localState).toBe("sent");
  });

  it("marks failed send as Not sent and Retry sends once without duplicating", async () => {
    const api = makeMockApi();
    const sendViaSocket = jest.fn().mockReturnValue(true);

    const { result } = renderHook(() =>
      useRoomMessages({
        roomId: "room-1",
        user: USER,
        connectionState: "connected",
        sendViaSocket,
        api,
      }),
    );

    await waitFor(() => expect(result.current.messages).toHaveLength(1));

    act(() => {
      result.current.sendMessage("Will fail");
    });

    const cid = result.current.messages[1].clientMessageId!;

    act(() => {
      result.current.handleErrorEvent({
        code: "ROOM_LOCKED",
        message: "Locked",
        clientMessageId: cid,
        timestamp: "2026-11-20T18:02:00Z",
      });
    });

    expect(result.current.messages[1].localState).toBe("failed");
    expect(result.current.messages[1].failReason).toBe("roomLocked");

    act(() => {
      result.current.retryMessage(cid);
    });

    expect(sendViaSocket).toHaveBeenCalledTimes(2);
    expect(result.current.messages).toHaveLength(2);
    expect(result.current.messages[1].localState).toBe("sending");
  });

  it("appends only missed messages on reconnect catch-up", async () => {
    const api = makeMockApi({
      getMessagesAfter: jest.fn().mockResolvedValue({
        messages: [
          makeMsg({ id: "m-1", body: "First" }),
          makeMsg({ id: "m-2", body: "Missed" }),
        ],
        nextCursor: null,
        hasMore: false,
      }),
    });

    const { result } = renderHook(() =>
      useRoomMessages({
        roomId: "room-1",
        user: USER,
        connectionState: "connected",
        sendViaSocket: jest.fn().mockReturnValue(true),
        api,
      }),
    );

    await waitFor(() => expect(result.current.messages).toHaveLength(1));

    await act(async () => {
      await result.current.catchUp();
    });

    expect(api.getMessagesAfter).toHaveBeenCalledWith("room-1", "m-1", 50);
    expect(result.current.messages.map((m) => m.id)).toEqual(["m-1", "m-2"]);
  });

  it("prepends older messages when paging and stops at hasMore === false", async () => {
    const getHistory = jest
      .fn()
      .mockResolvedValueOnce({
        messages: [makeMsg({ id: "m-2", body: "Newer" })],
        nextCursor: "cursor-1",
        hasMore: true,
      })
      .mockResolvedValueOnce({
        messages: [makeMsg({ id: "m-1", body: "Older" })],
        nextCursor: null,
        hasMore: false,
      });

    const api = makeMockApi({ getHistory });

    const { result } = renderHook(() =>
      useRoomMessages({
        roomId: "room-1",
        user: USER,
        connectionState: "connected",
        sendViaSocket: jest.fn().mockReturnValue(true),
        api,
      }),
    );

    await waitFor(() => expect(result.current.hasMore).toBe(true));

    await act(async () => {
      await result.current.loadEarlier();
    });

    expect(result.current.messages.map((m) => m.id)).toEqual(["m-1", "m-2"]);
    expect(result.current.hasMore).toBe(false);

    // Calling again does not fetch
    await act(async () => {
      await result.current.loadEarlier();
    });
    expect(getHistory).toHaveBeenCalledTimes(2);
  });
});
