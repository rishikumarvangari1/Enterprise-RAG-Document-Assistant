import axiosClient from "./axiosClient";
import { ENDPOINTS } from "../utils/constants";

export const loginUser = async (email, password) => {
  const response = await axiosClient.post(ENDPOINTS.LOGIN, { email, password });
  return response.data;
};

export const registerUser = async (email, password) => {
  const response = await axiosClient.post(ENDPOINTS.REGISTER, { email, password });
  return response.data;
};
